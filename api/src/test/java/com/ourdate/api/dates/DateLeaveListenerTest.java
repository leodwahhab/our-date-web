package com.ourdate.api.dates;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.ourdate.api.couple.CoupleLeaveListener.CoupleDissolution;
import com.ourdate.api.couple.CoupleLeaveListener.CoupleDissolution.Reason;
import com.ourdate.api.dates.DateRepository.DateRow;
import com.ourdate.api.dates.DateRepository.Status;
import com.ourdate.api.places.provider.TravelMode;
import org.junit.jupiter.api.Test;

class DateLeaveListenerTest {

	static final UUID ANA = UUID.randomUUID();

	static final UUID BRUNO = UUID.randomUUID();

	static final UUID COUPLE = UUID.randomUUID();

	DateRepository repo = mock(DateRepository.class);

	DateLeaveListener listener = new DateLeaveListener(repo);

	static DateRow date() {
		Instant now = Instant.now();
		return new DateRow(UUID.randomUUID(), COUPLE, null, "Date", now, Status.PLANNED, TravelMode.WALK, ANA, ANA, now,
				now);
	}

	@Test
	void leavingCopiesEachSharedDateForBothPeople() {
		DateRow first = date();
		DateRow second = date();
		given(repo.findOfCouple(COUPLE)).willReturn(List.of(first, second));

		listener.beforeCoupleDissolved(new CoupleDissolution(COUPLE, ANA, List.of(ANA, BRUNO), Reason.LEFT));

		verify(repo).copyForMember(eq(first.id()), any(), eq(ANA));
		verify(repo).copyForMember(eq(first.id()), any(), eq(BRUNO));
		verify(repo).copyForMember(eq(second.id()), any(), eq(ANA));
		verify(repo).copyForMember(eq(second.id()), any(), eq(BRUNO));
	}

	@Test
	void deletingAnAccountCopiesOnlyForThePartner() {
		DateRow first = date();
		given(repo.findOfCouple(COUPLE)).willReturn(List.of(first));

		listener.beforeCoupleDissolved(new CoupleDissolution(COUPLE, ANA, List.of(ANA, BRUNO), Reason.ACCOUNT_DELETED));

		verify(repo, times(1)).copyForMember(eq(first.id()), any(), eq(BRUNO));
		verify(repo, never()).copyForMember(any(), any(), eq(ANA));
	}

}
