package com.ourdate.api.couple;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.ourdate.api.couple.CoupleLeaveListener.CoupleDissolution;
import com.ourdate.api.couple.CoupleLeaveListener.CoupleDissolution.Reason;
import com.ourdate.api.couple.CoupleRepository.Couple;
import com.ourdate.api.couple.CoupleRepository.Invite;
import com.ourdate.api.couple.CoupleRepository.Member;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creating, inviting to and joining a couple (docs/plan-couples.md). A couple has at most 2
 * members and a user is in at most one couple. Every change to a couple locks its row first
 * ({@link CoupleRepository#lockCouple}); the database constraints back up both rules.
 */
@Service
public class CoupleService {

	static final Duration INVITE_TTL = Duration.ofDays(7);

	static final int MAX_MEMBERS = 2;

	private static final int CODE_ATTEMPTS = 5;

	/** The caller's couple as they see it. */
	record CoupleView(UUID id, Instant createdAt, Member partner, Invite invite) {
	}

	record InvitePreview(String code, Member inviter, Instant expiresAt) {
	}

	private final CoupleRepository couples;

	private final InviteCodes codes;

	private final Clock clock;

	private final ObjectProvider<CoupleLeaveListener> leaveListeners;

	public CoupleService(CoupleRepository couples, InviteCodes codes, Clock clock,
			ObjectProvider<CoupleLeaveListener> leaveListeners) {
		this.couples = couples;
		this.codes = codes;
		this.clock = clock;
		this.leaveListeners = leaveListeners;
	}

	@Transactional(readOnly = true)
	public Optional<CoupleView> findMyCouple(UUID userId) {
		return this.couples.findCoupleIdOf(userId).flatMap(this.couples::findCouple).map(c -> view(c, userId));
	}

	/** Creates a couple with the caller as its only member, plus a first invite. */
	@Transactional
	public CoupleView create(UUID userId) {
		if (this.couples.findCoupleIdOf(userId).isPresent()) {
			throw CoupleErrors.alreadyInCouple();
		}
		UUID coupleId = UUID.randomUUID();
		this.couples.insertCouple(coupleId);
		try {
			this.couples.insertMember(coupleId, userId, 1);
		}
		catch (DuplicateKeyException ex) {
			// A concurrent request put the user in another couple.
			throw CoupleErrors.alreadyInCouple();
		}
		newInvite(coupleId, userId);
		return view(this.couples.findCouple(coupleId).orElseThrow(), userId);
	}

	/** Replaces the couple's invite with a fresh 7-day code. The old code stops working. */
	@Transactional
	public CoupleView regenerateInvite(UUID userId) {
		UUID coupleId = this.couples.findCoupleIdOf(userId).orElseThrow(CoupleErrors::notInCouple);
		Couple couple = this.couples.lockCouple(coupleId).orElseThrow(CoupleErrors::notInCouple);
		if (this.couples.findMembers(coupleId).size() >= MAX_MEMBERS) {
			throw CoupleErrors.coupleFull();
		}
		newInvite(coupleId, userId);
		return view(couple, userId);
	}

	/** Who invited the caller, after the same checks as {@link #join}, so the page can show errors early. */
	@Transactional(readOnly = true)
	public InvitePreview previewInvite(UUID userId, String rawCode) {
		Invite invite = findInvite(rawCode);
		List<Member> members = this.couples.findMembers(invite.coupleId());
		checkCanJoin(userId, invite, members);
		Member inviter = members.stream()
			.filter(m -> m.userId().equals(invite.createdBy()))
			.findFirst()
			.orElse(members.getFirst());
		return new InvitePreview(invite.code(), inviter, invite.expiresAt());
	}

	/** Joins the invite's couple. No approval step. Invites are single use. */
	@Transactional
	public CoupleView join(UUID userId, String rawCode) {
		Invite found = findInvite(rawCode);
		Couple couple = this.couples.lockCouple(found.coupleId()).orElseThrow(CoupleErrors::inviteNotFound);
		// Re-read under the lock: a concurrent join or regenerate may have consumed or replaced it.
		Invite invite = this.couples.findInvite(found.code())
			.filter(i -> i.coupleId().equals(couple.id()))
			.orElseThrow(CoupleErrors::inviteNotFound);
		checkCanJoin(userId, invite, this.couples.findMembers(couple.id()));
		try {
			this.couples.insertMember(couple.id(), userId, 2);
		}
		catch (DuplicateKeyException ex) {
			throw isOneCouplePerUser(ex) ? CoupleErrors.alreadyInCouple() : CoupleErrors.coupleFull();
		}
		this.couples.deleteInviteOfCouple(couple.id());
		return view(couple, userId);
	}

	/**
	 * "Leave our couple". Dissolves the whole couple: both members become solo and the invite stops
	 * working. Each person keeps their own data; {@link CoupleLeaveListener}s copy couple-owned data
	 * first.
	 */
	@Transactional
	public void leave(UUID userId) {
		if (!dissolve(userId, Reason.LEFT)) {
			throw CoupleErrors.notInCouple();
		}
	}

	/** The account-deletion form of {@link #leave}: a solo user has nothing to leave. */
	@Transactional
	public void leaveBeforeAccountDeletion(UUID userId) {
		dissolve(userId, Reason.ACCOUNT_DELETED);
	}

	/** @return false if the user is not in a couple */
	private boolean dissolve(UUID userId, Reason reason) {
		Optional<UUID> coupleId = this.couples.findCoupleIdOf(userId);
		if (coupleId.isEmpty() || this.couples.lockCouple(coupleId.get()).isEmpty()) {
			return false;
		}
		List<UUID> memberIds = this.couples.findMembers(coupleId.get()).stream().map(Member::userId).toList();
		if (!memberIds.contains(userId)) {
			// The partner dissolved the couple while we waited for the lock.
			return false;
		}
		CoupleDissolution dissolution = new CoupleDissolution(coupleId.get(), userId, memberIds, reason);
		this.leaveListeners.orderedStream().forEach(listener -> listener.beforeCoupleDissolved(dissolution));
		this.couples.deleteCouple(coupleId.get());
		return true;
	}

	private Invite findInvite(String rawCode) {
		String code = InviteCodes.normalize(rawCode);
		if (code == null) {
			throw CoupleErrors.inviteNotFound();
		}
		return this.couples.findInvite(code).orElseThrow(CoupleErrors::inviteNotFound);
	}

	private void checkCanJoin(UUID userId, Invite invite, List<Member> members) {
		if (!invite.expiresAt().isAfter(this.clock.instant())) {
			throw CoupleErrors.inviteExpired();
		}
		Optional<UUID> current = this.couples.findCoupleIdOf(userId);
		if (current.isPresent()) {
			throw current.get().equals(invite.coupleId()) ? CoupleErrors.alreadyInThisCouple()
					: CoupleErrors.alreadyInCouple();
		}
		if (members.size() >= MAX_MEMBERS) {
			throw CoupleErrors.coupleFull();
		}
	}

	private void newInvite(UUID coupleId, UUID createdBy) {
		Instant expiresAt = this.clock.instant().plus(INVITE_TTL);
		for (int attempt = 0; attempt < CODE_ATTEMPTS; attempt++) {
			if (this.couples.replaceInvite(coupleId, this.codes.next(), createdBy, expiresAt)) {
				return;
			}
		}
		throw new IllegalStateException("Could not generate a unique invite code");
	}

	private CoupleView view(Couple couple, UUID userId) {
		List<Member> members = this.couples.findMembers(couple.id());
		Member partner = members.stream().filter(m -> !m.userId().equals(userId)).findFirst().orElse(null);
		Invite invite = members.size() < MAX_MEMBERS ? this.couples.findInviteOfCouple(couple.id()).orElse(null)
				: null;
		return new CoupleView(couple.id(), couple.createdAt(), partner, invite);
	}

	private static boolean isOneCouplePerUser(DuplicateKeyException ex) {
		String message = ex.getMostSpecificCause().getMessage();
		return message != null && message.contains(CoupleRepository.ONE_COUPLE_PER_USER);
	}

}
