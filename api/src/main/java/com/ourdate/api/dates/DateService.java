package com.ourdate.api.dates;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import com.ourdate.api.couple.PartnerLookup;
import com.ourdate.api.dates.DateRepository.DateRow;
import com.ourdate.api.dates.DateRepository.Note;
import com.ourdate.api.dates.DateRepository.Person;
import com.ourdate.api.dates.DateRepository.Status;
import com.ourdate.api.dates.DateRepository.StopPlace;
import com.ourdate.api.places.provider.TravelMode;
import com.ourdate.api.visits.VisitService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Dates (docs/plan-dates.md): a plan with a title, a start time, a travel mode, ordered stops and
 * notes.
 *
 * <p>
 * <b>Ownership</b>: a date made by someone in a couple belongs to the couple, and both partners
 * see and edit it (last write wins, no approval). A date made while solo is personal: only its
 * owner sees it, also after they join a couple. Leaving turns each shared date into a personal
 * copy per member ({@link DateLeaveListener}).
 *
 * <p>
 * <b>Notes</b>: one per author. Both partners read each other's notes on a shared date; each
 * person edits only their own.
 *
 * <p>
 * <b>Status</b>: {@code PLANNED} until someone answers "Did this happen?" after the start time:
 * confirming makes it {@code DONE} and creates the visits in the same transaction, cancelling
 * makes it {@code CANCELLED} with no visits. Nothing is confirmed automatically. Done and
 * cancelled dates can't be edited, only deleted.
 */
@Service
public class DateService {

	/** The route provider takes at most 25 points. */
	public static final int MAX_STOPS = 25;

	/** Which dates to list, relative to now. */
	public enum When {

		/** Starting now or later, soonest first. */
		UPCOMING,

		/** Started before now, most recent first. */
		PAST

	}

	/** What a person writes when making or editing a date. {@code note} is their own note. */
	public record DateInput(String title, Instant startsAt, TravelMode travelMode, List<UUID> stopPlaceIds,
			String note) {
	}

	/** A date as the viewer sees it. */
	public record DateView(DateRow date, List<StopPlace> stops, List<Note> notes, Person createdBy,
			Person updatedBy, boolean awaitingConfirmation) {
	}

	private final DateRepository dates;

	private final PartnerLookup partners;

	private final VisitService visits;

	private final Clock clock;

	DateService(DateRepository dates, PartnerLookup partners, VisitService visits, Clock clock) {
		this.dates = dates;
		this.partners = partners;
		this.visits = visits;
		this.clock = clock;
	}

	/**
	 * Plans a date: shared with the caller's couple if they are in one, personal otherwise.
	 * @throws com.ourdate.api.error.ApiException {@code place_not_found}, {@code too_many_stops}
	 */
	@Transactional
	public DateView create(UUID userId, DateInput input) {
		checkStops(input.stopPlaceIds());
		UUID coupleId = this.partners.coupleIdOf(userId).orElse(null);
		UUID id = UUID.randomUUID();
		Instant now = this.clock.instant();
		this.dates.insert(new DateRow(id, coupleId, coupleId == null ? userId : null, input.title().strip(),
				input.startsAt(), Status.PLANNED, input.travelMode(), userId, userId, now, now));
		this.dates.replaceStops(id, input.stopPlaceIds());
		this.dates.setNote(id, userId, clean(input.note()));
		return view(this.dates.findVisible(userId, id).orElseThrow());
	}

	/** @throws com.ourdate.api.error.ApiException {@code date_not_found} */
	@Transactional(readOnly = true)
	public DateView get(UUID userId, UUID dateId) {
		return view(this.dates.findVisible(userId, dateId).orElseThrow(DateErrors::dateNotFound));
	}

	/**
	 * The dates the caller may see (theirs and their couple's).
	 * @param when upcoming or past only; {@code null} for all, soonest first
	 */
	@Transactional(readOnly = true)
	public List<DateView> list(UUID userId, When when) {
		Instant now = this.clock.instant();
		List<DateRow> rows = when == null ? this.dates.findVisibleTo(userId, null, null, false)
				: when == When.UPCOMING ? this.dates.findVisibleTo(userId, now, null, false)
						: this.dates.findVisibleTo(userId, null, now, true);
		return views(rows);
	}

	/**
	 * Replaces the plan (title, time, travel mode, stops) and the caller's own note. Last write
	 * wins.
	 * @throws com.ourdate.api.error.ApiException {@code date_not_found}, {@code date_closed},
	 * {@code place_not_found}, {@code too_many_stops}
	 */
	@Transactional
	public DateView update(UUID userId, UUID dateId, DateInput input) {
		DateRow date = lockOpen(userId, dateId);
		checkStops(input.stopPlaceIds());
		this.dates.update(date.id(), input.title().strip(), input.startsAt(), input.travelMode(), userId);
		this.dates.replaceStops(date.id(), input.stopPlaceIds());
		this.dates.setNote(date.id(), userId, clean(input.note()));
		return view(this.dates.findVisible(userId, dateId).orElseThrow());
	}

	/**
	 * Replaces the ordered stops.
	 * @throws com.ourdate.api.error.ApiException {@code date_not_found}, {@code date_closed},
	 * {@code place_not_found}, {@code too_many_stops}
	 */
	@Transactional
	public DateView setStops(UUID userId, UUID dateId, List<UUID> placeIds) {
		DateRow date = lockOpen(userId, dateId);
		checkStops(placeIds);
		this.dates.replaceStops(date.id(), placeIds);
		this.dates.touch(date.id(), userId);
		return view(this.dates.findVisible(userId, dateId).orElseThrow());
	}

	/**
	 * Adds a stop at the end ("Add to a date" from a place).
	 * @throws com.ourdate.api.error.ApiException {@code date_not_found}, {@code date_closed},
	 * {@code place_not_found}, {@code too_many_stops}
	 */
	@Transactional
	public DateView addStop(UUID userId, UUID dateId, UUID placeId) {
		DateRow date = lockOpen(userId, dateId);
		List<UUID> stops = new ArrayList<>(this.dates.stopPlaceIds(date.id()));
		stops.add(placeId);
		checkStops(stops);
		this.dates.replaceStops(date.id(), stops);
		this.dates.touch(date.id(), userId);
		return view(this.dates.findVisible(userId, dateId).orElseThrow());
	}

	/**
	 * Deletes a date for everyone who can see it. Visits it created stay (they lose the link).
	 * @throws com.ourdate.api.error.ApiException {@code date_not_found}
	 */
	@Transactional
	public void delete(UUID userId, UUID dateId) {
		DateRow date = this.dates.lockVisible(userId, dateId).orElseThrow(DateErrors::dateNotFound);
		this.dates.delete(date.id());
	}

	/**
	 * "Did this happen?" Yes: the date is done and everyone on it gets a visit at each stop, in
	 * this transaction. On a shared date that is both partners (joint visits); on a personal date
	 * only its owner. Idempotent: confirming again changes nothing and creates no new visits.
	 * @param visitedOn the date's day in the caller's time zone ({@code null}: its UTC day); must be
	 * within a day of the start time's UTC day
	 * @throws com.ourdate.api.error.ApiException {@code date_not_found}, {@code date_not_started},
	 * {@code date_cancelled}, {@code invalid_visit_date}
	 */
	@Transactional
	public DateView confirm(UUID userId, UUID dateId, LocalDate visitedOn) {
		DateRow date = this.dates.lockVisible(userId, dateId).orElseThrow(DateErrors::dateNotFound);
		if (date.status() == Status.CANCELLED) {
			throw DateErrors.dateCancelled();
		}
		if (date.startsAt().isAfter(this.clock.instant())) {
			throw DateErrors.dateNotStarted();
		}
		LocalDate utcDay = LocalDate.ofInstant(date.startsAt(), ZoneOffset.UTC);
		LocalDate day = visitedOn == null ? utcDay : visitedOn;
		if (day.isBefore(utcDay.minusDays(1)) || day.isAfter(utcDay.plusDays(1))) {
			throw DateErrors.invalidVisitDate();
		}
		if (date.status() != Status.DONE) {
			this.dates.setStatus(date.id(), Status.DONE, userId);
		}
		List<UUID> places = this.dates.stopPlaceIds(date.id());
		if (date.shared()) {
			this.visits.createJointVisits(userId, date.id(), places, day);
		}
		else {
			this.visits.createOwnVisits(userId, date.id(), places, day);
		}
		return view(this.dates.findVisible(userId, dateId).orElseThrow());
	}

	/**
	 * "Did this happen?" No (or "we're not doing this"): the date is cancelled and no visits are
	 * created. Idempotent.
	 * @throws com.ourdate.api.error.ApiException {@code date_not_found}, {@code date_already_done}
	 */
	@Transactional
	public DateView cancel(UUID userId, UUID dateId) {
		DateRow date = this.dates.lockVisible(userId, dateId).orElseThrow(DateErrors::dateNotFound);
		if (date.status() == Status.DONE) {
			throw DateErrors.dateAlreadyDone();
		}
		if (date.status() != Status.CANCELLED) {
			this.dates.setStatus(date.id(), Status.CANCELLED, userId);
		}
		return view(this.dates.findVisible(userId, dateId).orElseThrow());
	}

	private DateRow lockOpen(UUID userId, UUID dateId) {
		DateRow date = this.dates.lockVisible(userId, dateId).orElseThrow(DateErrors::dateNotFound);
		if (date.status() != Status.PLANNED) {
			throw DateErrors.dateClosed();
		}
		return date;
	}

	private void checkStops(List<UUID> placeIds) {
		if (placeIds.size() > MAX_STOPS) {
			throw DateErrors.tooManyStops();
		}
		if (!this.dates.existingPlaces(placeIds).containsAll(new HashSet<>(placeIds))) {
			throw DateErrors.placeNotFound();
		}
	}

	private DateView view(DateRow row) {
		return views(List.of(row)).getFirst();
	}

	private List<DateView> views(List<DateRow> rows) {
		List<UUID> ids = rows.stream().map(DateRow::id).toList();
		Map<UUID, List<StopPlace>> stops = this.dates.stopsOf(ids);
		Map<UUID, List<Note>> notes = this.dates.notesOf(ids);
		Set<UUID> peopleIds = new HashSet<>();
		rows.forEach(r -> Stream.of(r.createdBy(), r.updatedBy()).filter(Objects::nonNull).forEach(peopleIds::add));
		Map<UUID, Person> people = this.dates.people(peopleIds);
		Instant now = this.clock.instant();
		return rows.stream()
			.map(r -> new DateView(r, stops.getOrDefault(r.id(), List.of()), notes.getOrDefault(r.id(), List.of()),
					Optional.ofNullable(r.createdBy()).map(people::get).orElse(null),
					Optional.ofNullable(r.updatedBy()).map(people::get).orElse(null),
					r.status() == Status.PLANNED && !r.startsAt().isAfter(now)))
			.toList();
	}

	private static String clean(String note) {
		return note == null || note.isBlank() ? null : note.strip();
	}

}
