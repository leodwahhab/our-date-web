package com.ourdate.api.dates;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.ourdate.api.couple.PartnerLookup;
import com.ourdate.api.dates.DateRepository.DateRow;
import com.ourdate.api.dates.DateRepository.Status;
import com.ourdate.api.dates.DateService.DateInput;
import com.ourdate.api.error.ApiException;
import com.ourdate.api.places.provider.TravelMode;
import com.ourdate.api.visits.VisitService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class DateServiceTest {

	static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");

	static final UUID ANA = UUID.randomUUID();

	static final UUID COUPLE = UUID.randomUUID();

	static final UUID DATE = UUID.randomUUID();

	static final UUID CAFE = UUID.randomUUID();

	static final UUID PARK = UUID.randomUUID();

	DateRepository repo = mock(DateRepository.class);

	PartnerLookup partners = mock(PartnerLookup.class);

	VisitService visits = mock(VisitService.class);

	DateService service = new DateService(repo, partners, visits, Clock.fixed(NOW, ZoneOffset.UTC));

	static DateRow row(UUID coupleId, Status status, Instant startsAt) {
		return new DateRow(DATE, coupleId, coupleId == null ? ANA : null, "Friday night", startsAt, status,
				TravelMode.WALK, ANA, ANA, NOW, NOW);
	}

	static DateInput input(List<UUID> stops) {
		return new DateInput("  Friday night ", NOW.plusSeconds(86_400), TravelMode.WALK, stops, "  ");
	}

	@BeforeEach
	void views() {
		given(repo.stopsOf(anyCollection())).willReturn(Map.of());
		given(repo.notesOf(anyCollection())).willReturn(Map.of());
		given(repo.people(anyCollection())).willReturn(Map.of());
		given(repo.existingPlaces(anyCollection())).willReturn(Set.of(CAFE, PARK));
	}

	void stored(DateRow row) {
		given(repo.lockVisible(ANA, DATE)).willReturn(Optional.of(row));
		given(repo.findVisible(ANA, DATE)).willReturn(Optional.of(row));
		given(repo.stopPlaceIds(DATE)).willReturn(List.of(CAFE, PARK, CAFE));
	}

	@Test
	void aDateMadeInACoupleIsShared() {
		given(partners.coupleIdOf(ANA)).willReturn(Optional.of(COUPLE));
		given(repo.findVisible(eq(ANA), any())).willReturn(Optional.of(row(COUPLE, Status.PLANNED, NOW)));

		service.create(ANA, input(List.of(CAFE, PARK)));

		ArgumentCaptor<DateRow> inserted = ArgumentCaptor.forClass(DateRow.class);
		verify(repo).insert(inserted.capture());
		assertThat(inserted.getValue().coupleId()).isEqualTo(COUPLE);
		assertThat(inserted.getValue().ownerUserId()).isNull();
		assertThat(inserted.getValue().title()).isEqualTo("Friday night");
		assertThat(inserted.getValue().status()).isEqualTo(Status.PLANNED);
		verify(repo).replaceStops(inserted.getValue().id(), List.of(CAFE, PARK));
		// A blank note is no note.
		verify(repo).setNote(inserted.getValue().id(), ANA, null);
	}

	@Test
	void aDateMadeWhileSoloIsPersonal() {
		given(partners.coupleIdOf(ANA)).willReturn(Optional.empty());
		given(repo.findVisible(eq(ANA), any())).willReturn(Optional.of(row(null, Status.PLANNED, NOW)));

		service.create(ANA, input(List.of(CAFE)));

		ArgumentCaptor<DateRow> inserted = ArgumentCaptor.forClass(DateRow.class);
		verify(repo).insert(inserted.capture());
		assertThat(inserted.getValue().coupleId()).isNull();
		assertThat(inserted.getValue().ownerUserId()).isEqualTo(ANA);
	}

	@Test
	void unknownStopPlacesAreRejected() {
		UUID unknown = UUID.randomUUID();
		assertThatThrownBy(() -> service.create(ANA, input(List.of(CAFE, unknown))))
			.isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.code()).isEqualTo(DateErrors.PLACE_NOT_FOUND));
		verify(repo, never()).insert(any());
	}

	@Test
	void addingAStopAppendsIt() {
		stored(row(COUPLE, Status.PLANNED, NOW.plusSeconds(3600)));

		service.addStop(ANA, DATE, PARK);

		verify(repo).replaceStops(DATE, List.of(CAFE, PARK, CAFE, PARK));
		verify(repo).touch(DATE, ANA);
	}

	@Test
	void doneDatesCantBeEdited() {
		stored(row(COUPLE, Status.DONE, NOW.minusSeconds(3600)));

		assertThatThrownBy(() -> service.update(ANA, DATE, input(List.of(CAFE))))
			.isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.code()).isEqualTo(DateErrors.DATE_CLOSED));
		assertThatThrownBy(() -> service.setStops(ANA, DATE, List.of(CAFE)))
			.isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.code()).isEqualTo(DateErrors.DATE_CLOSED));
	}

	@Test
	void confirmingASharedDateCreatesJointVisitsForTheDatesDay() {
		stored(row(COUPLE, Status.PLANNED, Instant.parse("2026-11-28T23:30:00Z")));

		service.confirm(ANA, DATE, LocalDate.of(2026, 11, 28));

		verify(repo).setStatus(DATE, Status.DONE, ANA);
		verify(visits).createJointVisits(ANA, DATE, List.of(CAFE, PARK, CAFE), LocalDate.of(2026, 11, 28));
		verify(visits, never()).createOwnVisits(any(), any(), any(), any());
	}

	@Test
	void confirmingAPersonalDateCreatesOnlyTheOwnersVisits() {
		stored(row(null, Status.PLANNED, Instant.parse("2026-11-28T23:30:00Z")));

		service.confirm(ANA, DATE, null);

		verify(visits).createOwnVisits(ANA, DATE, List.of(CAFE, PARK, CAFE), LocalDate.of(2026, 11, 28));
		verify(visits, never()).createJointVisits(any(), any(), any(), any());
	}

	@Test
	void confirmingTwiceKeepsTheStatusAndReliesOnIdempotentVisits() {
		stored(row(COUPLE, Status.DONE, NOW.minusSeconds(3600)));

		service.confirm(ANA, DATE, null);

		verify(repo, never()).setStatus(any(), any(), any());
		verify(visits).createJointVisits(eq(ANA), eq(DATE), any(), any());
	}

	@Test
	void confirmingBeforeTheDateConflicts() {
		stored(row(COUPLE, Status.PLANNED, NOW.plusSeconds(60)));

		assertThatThrownBy(() -> service.confirm(ANA, DATE, null)).isInstanceOfSatisfying(ApiException.class,
				e -> assertThat(e.code()).isEqualTo(DateErrors.DATE_NOT_STARTED));
		verify(visits, never()).createJointVisits(any(), any(), any(), any());
	}

	@Test
	void confirmingACancelledDateConflicts() {
		stored(row(COUPLE, Status.CANCELLED, NOW.minusSeconds(60)));

		assertThatThrownBy(() -> service.confirm(ANA, DATE, null)).isInstanceOfSatisfying(ApiException.class,
				e -> assertThat(e.code()).isEqualTo(DateErrors.DATE_CANCELLED));
	}

	@Test
	void theConfirmedDayMustBeTheDatesDay() {
		stored(row(COUPLE, Status.PLANNED, Instant.parse("2026-11-28T23:30:00Z")));

		assertThatThrownBy(() -> service.confirm(ANA, DATE, LocalDate.of(2026, 11, 20)))
			.isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.code()).isEqualTo(DateErrors.INVALID_VISIT_DATE));
		// One day of slack for time zones.
		service.confirm(ANA, DATE, LocalDate.of(2026, 11, 29));
		verify(visits).createJointVisits(ANA, DATE, List.of(CAFE, PARK, CAFE), LocalDate.of(2026, 11, 29));
	}

	@Test
	void cancellingCreatesNoVisits() {
		stored(row(COUPLE, Status.PLANNED, NOW.minusSeconds(60)));

		service.cancel(ANA, DATE);

		verify(repo).setStatus(DATE, Status.CANCELLED, ANA);
		verify(visits, never()).createJointVisits(any(), any(), any(), any());
		verify(visits, never()).createOwnVisits(any(), any(), any(), any());
	}

	@Test
	void aDoneDateCantBeCancelled() {
		stored(row(COUPLE, Status.DONE, NOW.minusSeconds(60)));

		assertThatThrownBy(() -> service.cancel(ANA, DATE)).isInstanceOfSatisfying(ApiException.class,
				e -> assertThat(e.code()).isEqualTo(DateErrors.DATE_ALREADY_DONE));
	}

	@Test
	void aPastPlannedDateAwaitsConfirmation() {
		stored(row(COUPLE, Status.PLANNED, NOW.minusSeconds(60)));
		assertThat(service.get(ANA, DATE).awaitingConfirmation()).isTrue();
	}

	@Test
	void aFutureDateDoesNotAwaitConfirmation() {
		stored(row(COUPLE, Status.PLANNED, NOW.plusSeconds(60)));
		assertThat(service.get(ANA, DATE).awaitingConfirmation()).isFalse();
	}

	@Test
	void someoneWhoCantSeeTheDateGetsNotFound() {
		given(repo.findVisible(ANA, DATE)).willReturn(Optional.empty());
		given(repo.lockVisible(ANA, DATE)).willReturn(Optional.empty());

		assertThatThrownBy(() -> service.get(ANA, DATE)).isInstanceOfSatisfying(ApiException.class,
				e -> assertThat(e.code()).isEqualTo(DateErrors.DATE_NOT_FOUND));
		assertThatThrownBy(() -> service.delete(ANA, DATE)).isInstanceOfSatisfying(ApiException.class,
				e -> assertThat(e.code()).isEqualTo(DateErrors.DATE_NOT_FOUND));
		verify(repo, never()).delete(any());
	}

}
