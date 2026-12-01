package com.ourdate.api.visits;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.ourdate.api.couple.PartnerLookup;
import com.ourdate.api.visits.VisitRepository.VisibleVisit;
import com.ourdate.api.visits.VisitRepository.Visit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Visits: "we've been here" records. A visit belongs to the person who logged it; only they can
 * change or delete it.
 *
 * <p>
 * <b>Joint</b>: a visit is visible to someone other than its owner iff {@code withPartner} is true
 * AND it was logged for the couple that owner and viewer are both in right now (the visit stores
 * that couple's id). Everything is computed at read time: leaving dissolves the couple, so the
 * ex-partner's joint visits disappear from view without any row changing, and a later partner
 * never sees visits made with someone else. The note travels with the visit, so the partner sees
 * it on joint visits only.
 */
@Service
public class VisitService {

	/** What a person writes when logging or editing a visit. */
	public record VisitInput(VisitedOn visitedOn, boolean withPartner, Integer rating, String note) {
	}

	private final VisitRepository visits;

	private final PartnerLookup partners;

	private final Clock clock;

	VisitService(VisitRepository visits, PartnerLookup partners, Clock clock) {
		this.visits = visits;
		this.partners = partners;
		this.clock = clock;
	}

	/**
	 * Logs a visit for the caller.
	 * @throws com.ourdate.api.error.ApiException {@code place_not_found}, {@code partner_required},
	 * {@code visit_date_in_future}
	 */
	@Transactional
	public VisibleVisit create(UUID userId, UUID placeId, VisitInput input) {
		checkDate(input.visitedOn());
		if (!this.visits.placeExists(placeId)) {
			throw VisitErrors.placeNotFound();
		}
		UUID coupleId = input.withPartner() ? currentCoupleWithPartner(userId) : null;
		UUID id = UUID.randomUUID();
		this.visits.insert(id, userId, placeId, input.visitedOn(), coupleId, input.rating(), clean(input.note()));
		return this.visits.findVisible(userId, id).orElseThrow();
	}

	/**
	 * Replaces the caller's visit's date, with-partner flag, rating and note.
	 * <p>
	 * A visit that already was "with my partner" keeps the couple it was logged for, so editing an
	 * old visit after a new couple formed doesn't show it to the new partner. Switching it on
	 * records the current couple.
	 * @throws com.ourdate.api.error.ApiException {@code visit_not_found}, {@code not_visit_owner},
	 * {@code partner_required}, {@code visit_date_in_future}
	 */
	@Transactional
	public VisibleVisit update(UUID userId, UUID visitId, VisitInput input) {
		checkDate(input.visitedOn());
		Visit visit = lockOwned(userId, visitId);
		UUID coupleId = !input.withPartner() ? null
				: visit.withPartner() ? visit.coupleId() : currentCoupleWithPartner(userId);
		this.visits.update(visitId, input.visitedOn(), coupleId, input.rating(), clean(input.note()));
		return this.visits.findVisible(userId, visitId).orElseThrow();
	}

	/** @throws com.ourdate.api.error.ApiException {@code visit_not_found}, {@code not_visit_owner} */
	@Transactional
	public void delete(UUID userId, UUID visitId) {
		lockOwned(userId, visitId);
		this.visits.delete(visitId);
	}

	/**
	 * The visits the caller may see: their own and their partner's joint ones, newest first.
	 * @param placeId only visits at this place, or {@code null} for all
	 */
	@Transactional(readOnly = true)
	public List<VisibleVisit> list(UUID userId, UUID placeId) {
		return placeId == null ? this.visits.findVisibleTo(userId) : this.visits.findVisibleTo(userId, placeId);
	}

	/**
	 * For the dates plan: a confirmed date creates one visit per person per stop. Joins the caller's
	 * transaction (call it inside the confirm transaction, after locking the date).
	 * <p>
	 * When {@code confirmingUserId} has a partner, both get a joint visit ({@code withPartner} =
	 * true, recorded for their current couple) at each distinct place. When they are solo (e.g. a
	 * personal copy kept after leaving), only they get a visit, not joint. Visits have the date's
	 * day ({@code visitedOn}, DAY precision; {@code null} for none), no rating and no note, and
	 * {@code date_id} = {@code dateId}.
	 * <p>
	 * Idempotent: a person who already has a visit for this date and place doesn't get another,
	 * so confirming twice creates nothing new. Places must exist.
	 * @return ids of the visits created by this call
	 */
	@Transactional
	public List<UUID> createJointVisits(UUID confirmingUserId, UUID dateId, Collection<UUID> placeIds,
			LocalDate visitedOn) {
		Optional<UUID> partner = this.partners.partnerOf(confirmingUserId);
		UUID coupleId = partner.isPresent() ? this.partners.coupleIdOf(confirmingUserId).orElseThrow() : null;
		List<UUID> people = partner.map(p -> List.of(confirmingUserId, p)).orElse(List.of(confirmingUserId));
		return insertForDate(people, coupleId, dateId, placeIds, visitedOn);
	}

	/**
	 * Like {@link #createJointVisits} for a personal date (made while solo, or the copy kept after
	 * leaving): only {@code userId} gets a visit at each place, never joint, even if they are in a
	 * couple now (their current partner wasn't on that date). Idempotent the same way.
	 * @return ids of the visits created by this call
	 */
	@Transactional
	public List<UUID> createOwnVisits(UUID userId, UUID dateId, Collection<UUID> placeIds, LocalDate visitedOn) {
		return insertForDate(List.of(userId), null, dateId, placeIds, visitedOn);
	}

	private List<UUID> insertForDate(List<UUID> people, UUID coupleId, UUID dateId, Collection<UUID> placeIds,
			LocalDate visitedOn) {
		List<UUID> created = new ArrayList<>();
		for (UUID placeId : new LinkedHashSet<>(placeIds)) {
			for (UUID person : people) {
				this.visits.insertForDate(UUID.randomUUID(), person, placeId, dateId, visitedOn, coupleId)
					.ifPresent(created::add);
			}
		}
		return created;
	}

	private Visit lockOwned(UUID userId, UUID visitId) {
		Visit visit = this.visits.lock(visitId).orElseThrow(VisitErrors::visitNotFound);
		if (!visit.userId().equals(userId)) {
			// Don't reveal visits the caller can't see.
			throw this.visits.findVisible(userId, visitId).isPresent() ? VisitErrors.notVisitOwner()
					: VisitErrors.visitNotFound();
		}
		return visit;
	}

	private UUID currentCoupleWithPartner(UUID userId) {
		if (this.partners.partnerOf(userId).isEmpty()) {
			throw VisitErrors.partnerRequired();
		}
		return this.partners.coupleIdOf(userId).orElseThrow(VisitErrors::partnerRequired);
	}

	/**
	 * Visits already happened. "Today" depends on the person's time zone, which the API doesn't
	 * know, so one day ahead of UTC is accepted.
	 */
	private void checkDate(VisitedOn visitedOn) {
		if (visitedOn != null && visitedOn.startsAfter(LocalDate.now(this.clock.withZone(ZoneOffset.UTC)).plusDays(1))) {
			throw VisitErrors.visitDateInFuture();
		}
	}

	private static String clean(String note) {
		return note == null || note.isBlank() ? null : note.strip();
	}

}
