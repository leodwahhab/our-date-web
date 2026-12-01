package com.ourdate.api.couple;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import com.ourdate.api.couple.CoupleLeaveListener.CoupleDissolution;
import com.ourdate.api.couple.CoupleLeaveListener.CoupleDissolution.Reason;
import com.ourdate.api.couple.CoupleRepository.Couple;
import com.ourdate.api.couple.CoupleRepository.Invite;
import com.ourdate.api.couple.CoupleRepository.Member;
import com.ourdate.api.couple.CoupleService.CoupleView;
import com.ourdate.api.error.ApiException;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DuplicateKeyException;

class CoupleServiceTest {

	static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");

	static final UUID ANA = UUID.fromString("00000000-0000-0000-0000-00000000000a");

	static final UUID BRUNO = UUID.fromString("00000000-0000-0000-0000-00000000000b");

	static final UUID COUPLE = UUID.fromString("00000000-0000-0000-0000-0000000000c1");

	static final UUID OTHER_COUPLE = UUID.fromString("00000000-0000-0000-0000-0000000000c2");

	static final Member ANA_MEMBER = new Member(ANA, 1, NOW, "Ana", null);

	static final Member BRUNO_MEMBER = new Member(BRUNO, 2, NOW, "Bruno", "https://example.com/b.png");

	CoupleRepository repo = mock();

	InviteCodes codes = mock();

	CoupleLeaveListener dates = mock();

	CoupleLeaveListener visits = mock();

	@SuppressWarnings("unchecked")
	ObjectProvider<CoupleLeaveListener> leaveListeners = mock(ObjectProvider.class);

	CoupleService service = new CoupleService(repo, codes, Clock.fixed(NOW, ZoneOffset.UTC), leaveListeners);

	Invite invite(Instant expiresAt) {
		return new Invite("K7M2QX9P", COUPLE, ANA, NOW.minusSeconds(60), expiresAt);
	}

	void anaHasACoupleWithInvite(Invite invite) {
		given(repo.findCouple(COUPLE)).willReturn(Optional.of(new Couple(COUPLE, NOW)));
		given(repo.lockCouple(COUPLE)).willReturn(Optional.of(new Couple(COUPLE, NOW)));
		given(repo.findMembers(COUPLE)).willReturn(List.of(ANA_MEMBER));
		given(repo.findInvite("K7M2QX9P")).willReturn(Optional.of(invite));
		given(repo.findInviteOfCouple(COUPLE)).willReturn(Optional.of(invite));
		given(repo.findCoupleIdOf(ANA)).willReturn(Optional.of(COUPLE));
	}

	static void assertCode(Runnable call, String code) {
		assertThatThrownBy(call::run).isInstanceOfSatisfying(ApiException.class,
				ex -> assertThat(ex.code()).isEqualTo(code));
	}

	@Test
	void createAddsTheCallerAndASevenDayInvite() {
		given(repo.findCoupleIdOf(ANA)).willReturn(Optional.empty());
		given(codes.next()).willReturn("K7M2QX9P");
		given(repo.replaceInvite(any(), eq("K7M2QX9P"), eq(ANA), any())).willReturn(true);
		given(repo.findCouple(any())).willReturn(Optional.of(new Couple(COUPLE, NOW)));
		given(repo.findMembers(COUPLE)).willReturn(List.of(ANA_MEMBER));
		given(repo.findInviteOfCouple(COUPLE)).willReturn(Optional.of(invite(NOW.plus(CoupleService.INVITE_TTL))));

		CoupleView view = service.create(ANA);

		verify(repo).insertMember(any(), eq(ANA), eq(1));
		verify(repo).replaceInvite(any(), eq("K7M2QX9P"), eq(ANA), eq(Instant.parse("2026-12-08T12:00:00Z")));
		assertThat(view.partner()).isNull();
		assertThat(view.invite().code()).isEqualTo("K7M2QX9P");
	}

	@Test
	void createRejectsASecondCouple() {
		given(repo.findCoupleIdOf(ANA)).willReturn(Optional.of(COUPLE));

		assertCode(() -> service.create(ANA), CoupleErrors.ALREADY_IN_COUPLE);
		verify(repo, never()).insertCouple(any());
	}

	@Test
	void createMapsAConcurrentMembershipToAlreadyInCouple() {
		given(repo.findCoupleIdOf(ANA)).willReturn(Optional.empty());
		willThrow(new DuplicateKeyException("dup")).given(repo).insertMember(any(), eq(ANA), eq(1));

		assertCode(() -> service.create(ANA), CoupleErrors.ALREADY_IN_COUPLE);
	}

	@Test
	void createRetriesATakenCode() {
		given(repo.findCoupleIdOf(ANA)).willReturn(Optional.empty());
		given(codes.next()).willReturn("AAAAAAAA", "BBBBBBBB");
		given(repo.replaceInvite(any(), eq("AAAAAAAA"), any(), any())).willReturn(false);
		given(repo.replaceInvite(any(), eq("BBBBBBBB"), any(), any())).willReturn(true);
		given(repo.findCouple(any())).willReturn(Optional.of(new Couple(COUPLE, NOW)));

		service.create(ANA);

		verify(repo, times(2)).replaceInvite(any(), anyString(), any(), any());
	}

	@Test
	void joinAddsTheCallerAsSecondMemberAndConsumesTheInvite() {
		anaHasACoupleWithInvite(invite(NOW.plusSeconds(60)));
		given(repo.findCoupleIdOf(BRUNO)).willReturn(Optional.empty());

		CoupleView view = service.join(BRUNO, "k7m2-qx9p");

		verify(repo).insertMember(COUPLE, BRUNO, 2);
		verify(repo).deleteInviteOfCouple(COUPLE);
		assertThat(view.partner()).isEqualTo(ANA_MEMBER);
	}

	@Test
	void joinRejectsAnUnknownOrMalformedCode() {
		given(repo.findInvite(anyString())).willReturn(Optional.empty());

		assertCode(() -> service.join(BRUNO, "ZZZZZZZZ"), CoupleErrors.INVITE_NOT_FOUND);
		assertCode(() -> service.join(BRUNO, "nope"), CoupleErrors.INVITE_NOT_FOUND);
	}

	@Test
	void joinRejectsAnExpiredInvite() {
		anaHasACoupleWithInvite(invite(NOW));
		given(repo.findCoupleIdOf(BRUNO)).willReturn(Optional.empty());

		assertCode(() -> service.join(BRUNO, "K7M2QX9P"), CoupleErrors.INVITE_EXPIRED);
		verify(repo, never()).insertMember(any(), any(), anyInt());
	}

	@Test
	void joinRejectsSomeoneInAnotherCouple() {
		anaHasACoupleWithInvite(invite(NOW.plusSeconds(60)));
		given(repo.findCoupleIdOf(BRUNO)).willReturn(Optional.of(OTHER_COUPLE));

		assertCode(() -> service.join(BRUNO, "K7M2QX9P"), CoupleErrors.ALREADY_IN_COUPLE);
	}

	@Test
	void joinRejectsYourOwnInvite() {
		anaHasACoupleWithInvite(invite(NOW.plusSeconds(60)));

		assertCode(() -> service.join(ANA, "K7M2QX9P"), CoupleErrors.ALREADY_IN_THIS_COUPLE);
	}

	@Test
	void joinRejectsAFullCouple() {
		anaHasACoupleWithInvite(invite(NOW.plusSeconds(60)));
		given(repo.findMembers(COUPLE)).willReturn(List.of(ANA_MEMBER, BRUNO_MEMBER));
		given(repo.findCoupleIdOf(any())).willReturn(Optional.empty());

		assertCode(() -> service.join(UUID.randomUUID(), "K7M2QX9P"), CoupleErrors.COUPLE_FULL);
	}

	@Test
	void joinRejectsAnInviteReplacedWhileWaitingForTheLock() {
		anaHasACoupleWithInvite(invite(NOW.plusSeconds(60)));
		given(repo.findInvite("K7M2QX9P")).willReturn(Optional.of(invite(NOW.plusSeconds(60))), Optional.empty());

		assertCode(() -> service.join(BRUNO, "K7M2QX9P"), CoupleErrors.INVITE_NOT_FOUND);
	}

	@Test
	void joinMapsConstraintViolations() {
		anaHasACoupleWithInvite(invite(NOW.plusSeconds(60)));
		given(repo.findCoupleIdOf(BRUNO)).willReturn(Optional.empty());
		willThrow(new DuplicateKeyException("dup", new SQLException(
				"duplicate key value violates unique constraint \"couple_member_one_couple_per_user\"")))
			.willThrow(new DuplicateKeyException("dup",
					new SQLException("duplicate key value violates unique constraint \"couple_member_couple_slot_key\"")))
			.given(repo)
			.insertMember(COUPLE, BRUNO, 2);

		assertCode(() -> service.join(BRUNO, "K7M2QX9P"), CoupleErrors.ALREADY_IN_COUPLE);
		assertCode(() -> service.join(BRUNO, "K7M2QX9P"), CoupleErrors.COUPLE_FULL);
	}

	@Test
	void previewNamesTheInviter() {
		anaHasACoupleWithInvite(invite(NOW.plusSeconds(60)));
		given(repo.findCoupleIdOf(BRUNO)).willReturn(Optional.empty());

		assertThat(service.previewInvite(BRUNO, "K7M2QX9P").inviter()).isEqualTo(ANA_MEMBER);
	}

	@Test
	void regenerateReplacesTheInvite() {
		anaHasACoupleWithInvite(invite(NOW.plusSeconds(60)));
		given(codes.next()).willReturn("NEWCODE2");
		given(repo.replaceInvite(COUPLE, "NEWCODE2", ANA, NOW.plus(CoupleService.INVITE_TTL))).willReturn(true);

		service.regenerateInvite(ANA);

		verify(repo).lockCouple(COUPLE);
		verify(repo).replaceInvite(COUPLE, "NEWCODE2", ANA, NOW.plus(CoupleService.INVITE_TTL));
	}

	@Test
	void regenerateNeedsACoupleWithRoom() {
		given(repo.findCoupleIdOf(BRUNO)).willReturn(Optional.empty());
		assertCode(() -> service.regenerateInvite(BRUNO), CoupleErrors.NOT_IN_COUPLE);

		anaHasACoupleWithInvite(invite(NOW.plusSeconds(60)));
		given(repo.findMembers(COUPLE)).willReturn(List.of(ANA_MEMBER, BRUNO_MEMBER));
		assertCode(() -> service.regenerateInvite(ANA), CoupleErrors.COUPLE_FULL);
	}

	@Test
	void leaveRunsTheListenersThenDeletesTheWholeCouple() {
		anaHasACoupleWithInvite(invite(NOW.plusSeconds(60)));
		given(repo.findMembers(COUPLE)).willReturn(List.of(ANA_MEMBER, BRUNO_MEMBER));
		given(leaveListeners.orderedStream()).willReturn(Stream.of(dates, visits));

		given(repo.findCoupleIdOf(BRUNO)).willReturn(Optional.of(COUPLE));

		service.leave(BRUNO);

		CoupleDissolution expected = new CoupleDissolution(COUPLE, BRUNO, List.of(ANA, BRUNO), Reason.LEFT);
		InOrder order = inOrder(repo, dates, visits);
		order.verify(repo).lockCouple(COUPLE);
		order.verify(dates).beforeCoupleDissolved(expected);
		order.verify(visits).beforeCoupleDissolved(expected);
		order.verify(repo).deleteCouple(COUPLE);
		assertThat(expected.remainingUserId()).contains(ANA);
	}

	@Test
	void theSoleMemberLeavingDeletesTheCouple() {
		anaHasACoupleWithInvite(invite(NOW.plusSeconds(60)));
		given(leaveListeners.orderedStream()).willReturn(Stream.of(dates));

		service.leave(ANA);

		verify(dates).beforeCoupleDissolved(new CoupleDissolution(COUPLE, ANA, List.of(ANA), Reason.LEFT));
		verify(repo).deleteCouple(COUPLE);
	}

	@Test
	void aFailingListenerStopsTheLeave() {
		anaHasACoupleWithInvite(invite(NOW.plusSeconds(60)));
		given(leaveListeners.orderedStream()).willReturn(Stream.of(dates, visits));
		willThrow(new IllegalStateException("copy failed")).given(dates).beforeCoupleDissolved(any());

		assertThatThrownBy(() -> service.leave(ANA)).isInstanceOf(IllegalStateException.class);

		verify(visits, never()).beforeCoupleDissolved(any());
		verify(repo, never()).deleteCouple(any());
	}

	@Test
	void leaveWhenSoloIsNotInCouple() {
		given(repo.findCoupleIdOf(BRUNO)).willReturn(Optional.empty());

		assertCode(() -> service.leave(BRUNO), CoupleErrors.NOT_IN_COUPLE);
	}

	@Test
	void leaveAfterThePartnerDissolvedTheCoupleIsNotInCouple() {
		given(repo.findCoupleIdOf(BRUNO)).willReturn(Optional.of(COUPLE));
		given(repo.lockCouple(COUPLE)).willReturn(Optional.empty());

		assertCode(() -> service.leave(BRUNO), CoupleErrors.NOT_IN_COUPLE);
		verify(repo, never()).deleteCouple(any());
	}

	@Test
	void accountDeletionLeavesWithItsReasonAndIgnoresSoloUsers() {
		anaHasACoupleWithInvite(invite(NOW.plusSeconds(60)));
		given(repo.findMembers(COUPLE)).willReturn(List.of(ANA_MEMBER, BRUNO_MEMBER));
		given(leaveListeners.orderedStream()).willReturn(Stream.of(dates));
		given(repo.findCoupleIdOf(UUID.fromString("00000000-0000-0000-0000-0000000000ff"))).willReturn(Optional.empty());

		service.leaveBeforeAccountDeletion(ANA);
		service.leaveBeforeAccountDeletion(UUID.fromString("00000000-0000-0000-0000-0000000000ff"));

		verify(dates).beforeCoupleDissolved(
				new CoupleDissolution(COUPLE, ANA, List.of(ANA, BRUNO), Reason.ACCOUNT_DELETED));
		verify(repo, times(1)).deleteCouple(COUPLE);
	}

	@Test
	void aFullCoupleShowsThePartnerAndNoInvite() {
		anaHasACoupleWithInvite(invite(NOW.plusSeconds(60)));
		given(repo.findMembers(COUPLE)).willReturn(List.of(ANA_MEMBER, BRUNO_MEMBER));

		CoupleView view = service.findMyCouple(ANA).orElseThrow();

		assertThat(view.partner()).isEqualTo(BRUNO_MEMBER);
		assertThat(view.invite()).isNull();
	}

}
