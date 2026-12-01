package com.ourdate.api.visits;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.ourdate.api.couple.PartnerLookup;
import com.ourdate.api.error.ApiException;
import com.ourdate.api.places.provider.PlaceCategory;
import com.ourdate.api.visits.VisitRepository.Owner;
import com.ourdate.api.visits.VisitRepository.VisibleVisit;
import com.ourdate.api.visits.VisitRepository.Visit;
import com.ourdate.api.visits.VisitRepository.VisitPlace;
import com.ourdate.api.visits.VisitService.VisitInput;
import org.junit.jupiter.api.Test;

class VisitServiceTest {

	static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");

	static final UUID ANA = UUID.randomUUID();

	static final UUID BRUNO = UUID.randomUUID();

	static final UUID COUPLE = UUID.randomUUID();

	static final UUID OLD_COUPLE = UUID.randomUUID();

	static final UUID PLACE = UUID.randomUUID();

	static final UUID VISIT = UUID.randomUUID();

	VisitRepository repo = mock(VisitRepository.class);

	PartnerLookup partners = mock(PartnerLookup.class);

	VisitService service = new VisitService(repo, partners, Clock.fixed(NOW, ZoneOffset.UTC));

	static Visit visit(UUID owner, UUID coupleId) {
		return new Visit(VISIT, owner, PLACE, null, coupleId != null, coupleId, 4, "Lovely", null, NOW, NOW);
	}

	static VisibleVisit visible(Visit v) {
		return new VisibleVisit(v, new VisitPlace(PLACE, "osm", "N1", "Cafe", 1, 2, PlaceCategory.CAFE, null),
				new Owner(v.userId(), "Ana", null), v.withPartner());
	}

	void inCouple() {
		given(partners.partnerOf(ANA)).willReturn(Optional.of(BRUNO));
		given(partners.coupleIdOf(ANA)).willReturn(Optional.of(COUPLE));
	}

	static void assertCode(Runnable call, String code) {
		assertThatThrownBy(call::run).isInstanceOfSatisfying(ApiException.class,
				ex -> assertThat(ex.code()).isEqualTo(code));
	}

	@Test
	void logsASoloVisit() {
		given(repo.placeExists(PLACE)).willReturn(true);
		given(repo.findVisible(eq(ANA), any())).willReturn(Optional.of(visible(visit(ANA, null))));

		service.create(ANA, PLACE, new VisitInput(VisitedOn.parse("2024-03"), false, 4, "  Lovely  "));

		verify(repo).insert(any(), eq(ANA), eq(PLACE), eq(VisitedOn.parse("2024-03")), isNull(), eq(4), eq("Lovely"));
		verify(partners, never()).partnerOf(any());
	}

	@Test
	void aJointVisitRecordsTheCurrentCouple() {
		inCouple();
		given(repo.placeExists(PLACE)).willReturn(true);
		given(repo.findVisible(eq(ANA), any())).willReturn(Optional.of(visible(visit(ANA, COUPLE))));

		service.create(ANA, PLACE, new VisitInput(null, true, null, " "));

		verify(repo).insert(any(), eq(ANA), eq(PLACE), isNull(), eq(COUPLE), isNull(), isNull());
	}

	@Test
	void withPartnerNeedsAPartner() {
		given(repo.placeExists(PLACE)).willReturn(true);
		given(partners.partnerOf(ANA)).willReturn(Optional.empty());

		assertCode(() -> service.create(ANA, PLACE, new VisitInput(null, true, null, null)),
				VisitErrors.PARTNER_REQUIRED);
		verify(repo, never()).insert(any(), any(), any(), any(), any(), any(), any());
	}

	@Test
	void unknownPlace() {
		assertCode(() -> service.create(ANA, PLACE, new VisitInput(null, false, null, null)),
				VisitErrors.PLACE_NOT_FOUND);
	}

	@Test
	void futureDatesAreRejectedWithOneDayOfTimeZoneSlack() {
		given(repo.placeExists(PLACE)).willReturn(true);
		given(repo.findVisible(eq(ANA), any())).willReturn(Optional.of(visible(visit(ANA, null))));

		service.create(ANA, PLACE, new VisitInput(VisitedOn.parse("2026-12-02"), false, null, null));
		service.create(ANA, PLACE, new VisitInput(VisitedOn.parse("2026-12"), false, null, null));
		assertCode(() -> service.create(ANA, PLACE, new VisitInput(VisitedOn.parse("2026-12-03"), false, null, null)),
				VisitErrors.VISIT_DATE_IN_FUTURE);
		assertCode(() -> service.create(ANA, PLACE, new VisitInput(VisitedOn.parse("2027"), false, null, null)),
				VisitErrors.VISIT_DATE_IN_FUTURE);
	}

	@Test
	void onlyTheOwnerCanEditOrDelete() {
		given(repo.lock(VISIT)).willReturn(Optional.of(visit(BRUNO, COUPLE)));
		// Ana can see Bruno's joint visit, so she learns it isn't hers to change.
		given(repo.findVisible(ANA, VISIT)).willReturn(Optional.of(visible(visit(BRUNO, COUPLE))));

		assertCode(() -> service.update(ANA, VISIT, new VisitInput(null, false, 1, null)), VisitErrors.NOT_VISIT_OWNER);
		assertCode(() -> service.delete(ANA, VISIT), VisitErrors.NOT_VISIT_OWNER);
		verify(repo, never()).delete(any());
		verify(repo, never()).update(any(), any(), any(), any(), any());
	}

	@Test
	void someoneElsesInvisibleVisitIsNotFound() {
		given(repo.lock(VISIT)).willReturn(Optional.of(visit(BRUNO, null)));
		given(repo.findVisible(ANA, VISIT)).willReturn(Optional.empty());

		assertCode(() -> service.delete(ANA, VISIT), VisitErrors.VISIT_NOT_FOUND);
	}

	@Test
	void editingAnOldJointVisitKeepsItsCouple() {
		// Logged with an ex-partner; Ana is now in another couple.
		inCouple();
		given(repo.lock(VISIT)).willReturn(Optional.of(visit(ANA, OLD_COUPLE)));
		given(repo.findVisible(ANA, VISIT)).willReturn(Optional.of(visible(visit(ANA, OLD_COUPLE))));

		service.update(ANA, VISIT, new VisitInput(null, true, 5, "Still great"));

		verify(repo).update(VISIT, null, OLD_COUPLE, 5, "Still great");
	}

	@Test
	void switchingWithPartnerOnRecordsTheCurrentCoupleAndOffClearsIt() {
		inCouple();
		given(repo.lock(VISIT)).willReturn(Optional.of(visit(ANA, null)), Optional.of(visit(ANA, COUPLE)));
		given(repo.findVisible(ANA, VISIT)).willReturn(Optional.of(visible(visit(ANA, COUPLE))));

		service.update(ANA, VISIT, new VisitInput(null, true, null, null));
		service.update(ANA, VISIT, new VisitInput(null, false, null, null));

		verify(repo).update(VISIT, null, COUPLE, null, null);
		verify(repo).update(VISIT, null, null, null, null);
	}

	@Test
	void ownerDeletes() {
		given(repo.lock(VISIT)).willReturn(Optional.of(visit(ANA, null)));

		service.delete(ANA, VISIT);

		verify(repo).delete(VISIT);
	}

	@Test
	void aConfirmedDateCreatesOneJointVisitPerPartnerPerDistinctPlace() {
		inCouple();
		UUID date = UUID.randomUUID();
		UUID park = UUID.randomUUID();
		LocalDate day = LocalDate.of(2026, 11, 28);
		given(repo.insertForDate(any(), any(), any(), any(), any(), any()))
			.willAnswer(inv -> Optional.of(inv.getArgument(0, UUID.class)));

		List<UUID> created = service.createJointVisits(ANA, date, List.of(PLACE, park, PLACE), day);

		assertThat(created).hasSize(4);
		verify(repo).insertForDate(any(), eq(ANA), eq(PLACE), eq(date), eq(day), eq(COUPLE));
		verify(repo).insertForDate(any(), eq(BRUNO), eq(PLACE), eq(date), eq(day), eq(COUPLE));
		verify(repo).insertForDate(any(), eq(ANA), eq(park), eq(date), eq(day), eq(COUPLE));
		verify(repo).insertForDate(any(), eq(BRUNO), eq(park), eq(date), eq(day), eq(COUPLE));
	}

	@Test
	void aConfirmedDateWhileSoloCreatesOnlyMySoloVisits() {
		given(partners.partnerOf(ANA)).willReturn(Optional.empty());
		UUID date = UUID.randomUUID();
		given(repo.insertForDate(any(), any(), any(), any(), any(), any())).willReturn(Optional.empty());

		assertThat(service.createJointVisits(ANA, date, List.of(PLACE), null)).isEmpty();

		verify(repo, times(1)).insertForDate(any(), eq(ANA), eq(PLACE), eq(date), isNull(), isNull());
	}

	@Test
	void aConfirmedPersonalDateCreatesOnlyTheOwnersSoloVisitsEvenInACouple() {
		inCouple();
		UUID date = UUID.randomUUID();
		LocalDate day = LocalDate.of(2026, 11, 28);
		given(repo.insertForDate(any(), any(), any(), any(), any(), any()))
			.willAnswer(inv -> Optional.of(inv.getArgument(0, UUID.class)));

		assertThat(service.createOwnVisits(ANA, date, List.of(PLACE, PLACE), day)).hasSize(1);

		verify(repo, times(1)).insertForDate(any(), eq(ANA), eq(PLACE), eq(date), eq(day), isNull());
		verify(repo, never()).insertForDate(any(), eq(BRUNO), any(), any(), any(), any());
	}

}
