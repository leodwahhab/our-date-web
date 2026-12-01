package com.ourdate.api.places;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.ourdate.api.couple.PartnerLookup;
import com.ourdate.api.places.PlaceRepository.FlaggedPlace;
import com.ourdate.api.places.PlaceRepository.Flags;
import com.ourdate.api.places.PlaceRepository.Place;
import com.ourdate.api.places.PlaceRepository.Profile;
import com.ourdate.api.places.PlaceService.MarkersView;
import com.ourdate.api.places.PlaceService.PlaceView;
import com.ourdate.api.places.provider.LatLon;
import com.ourdate.api.places.provider.PlaceCategory;
import com.ourdate.api.places.provider.PlaceDetails;
import com.ourdate.api.places.provider.PlaceRef;
import com.ourdate.api.places.provider.ProviderException;
import com.ourdate.api.places.provider.ProviderPlace;
import org.junit.jupiter.api.Test;

class PlaceServiceTest {

	static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");

	static final Instant EARLIER = Instant.parse("2026-11-01T12:00:00Z");

	static final UUID ANA = UUID.randomUUID();

	static final UUID BRUNO = UUID.randomUUID();

	static final UUID PLACE_ID = UUID.randomUUID();

	static final PlaceRef REF = new PlaceRef("osm", "N1");

	static final ProviderPlace CLIENT = new ProviderPlace(REF, "Cafe (client copy)", new LatLon(1, 2),
			PlaceCategory.CAFE, null);

	static final ProviderPlace PROVIDER = new ProviderPlace(REF, "Cafe Real", new LatLon(1.0001, 2.0001),
			PlaceCategory.CAFE, "Rua A, 1");

	PlaceRepository repo = mock(PlaceRepository.class);

	PlaceDetailsLookup details = mock(PlaceDetailsLookup.class);

	PartnerLookup partners = mock(PartnerLookup.class);

	PlaceService service = new PlaceService(repo, details, partners, Clock.fixed(NOW, ZoneOffset.UTC));

	@Test
	void createsAPlaceFromTheProvidersSnapshot() {
		Place created = new Place(PLACE_ID, PROVIDER, true);
		given(repo.findByRef(REF)).willReturn(Optional.empty(), Optional.of(created));
		given(details.find(REF)).willReturn(Optional.of(new PlaceDetails(PROVIDER, null, null, null)));

		assertThat(service.upsert(CLIENT)).isEqualTo(created);
		verify(repo).insertIfAbsent(any(), eq(PROVIDER), eq(true));
	}

	@Test
	void fallsBackToTheClientSnapshotWhenTheProviderFails() {
		Place created = new Place(PLACE_ID, CLIENT, false);
		given(repo.findByRef(REF)).willReturn(Optional.empty(), Optional.of(created));
		given(details.find(REF)).willThrow(new ProviderException("busy"));

		assertThat(service.upsert(CLIENT)).isEqualTo(created);
		verify(repo).insertIfAbsent(any(), eq(CLIENT), eq(false));
	}

	@Test
	void returnsAVerifiedPlaceWithoutAskingTheProvider() {
		Place existing = new Place(PLACE_ID, PROVIDER, true);
		given(repo.findByRef(REF)).willReturn(Optional.of(existing));

		assertThat(service.upsert(CLIENT)).isEqualTo(existing);
		verifyNoInteractions(details);
		verify(repo, never()).insertIfAbsent(any(), any(), anyBoolean());
	}

	@Test
	void verifiesAnUnverifiedPlaceLater() {
		Place unverified = new Place(PLACE_ID, CLIENT, false);
		Place verified = new Place(PLACE_ID, PROVIDER, true);
		given(repo.findByRef(REF)).willReturn(Optional.of(unverified));
		given(details.find(REF)).willReturn(Optional.of(new PlaceDetails(PROVIDER, null, null, null)));
		given(repo.findById(PLACE_ID)).willReturn(Optional.of(verified));

		assertThat(service.upsert(CLIENT)).isEqualTo(verified);
		verify(repo).updateVerifiedSnapshot(PLACE_ID, PROVIDER);
	}

	@Test
	void setsOneFlagAndKeepsTheOther() {
		Place place = new Place(PLACE_ID, PROVIDER, true);
		given(repo.findById(PLACE_ID)).willReturn(Optional.of(place));
		given(repo.lockFlags(ANA, PLACE_ID)).willReturn(new Flags(false, true, null, EARLIER));

		service.setFlags(ANA, PLACE_ID, true, null);

		verify(repo).saveFlags(ANA, PLACE_ID, new Flags(true, true, NOW, EARLIER));
	}

	@Test
	void clearingKeepsNoTimestamp() {
		given(repo.findById(PLACE_ID)).willReturn(Optional.of(new Place(PLACE_ID, PROVIDER, true)));
		given(repo.lockFlags(ANA, PLACE_ID)).willReturn(new Flags(true, false, EARLIER, null));

		service.setFlags(ANA, PLACE_ID, false, false);

		verify(repo).saveFlags(ANA, PLACE_ID, Flags.NONE);
	}

	@Test
	void unknownPlace() {
		given(repo.findById(PLACE_ID)).willReturn(Optional.empty());

		assertThatThrownBy(() -> service.setFlags(ANA, PLACE_ID, true, null)).extracting("code")
			.isEqualTo(PlaceErrors.PLACE_NOT_FOUND);
		assertThatThrownBy(() -> service.get(ANA, PLACE_ID)).extracting("code").isEqualTo(PlaceErrors.PLACE_NOT_FOUND);
	}

	@Test
	void viewIncludesThePartnersFlags() {
		Place place = new Place(PLACE_ID, PROVIDER, true);
		given(repo.findById(PLACE_ID)).willReturn(Optional.of(place));
		given(partners.partnerOf(ANA)).willReturn(Optional.of(BRUNO));
		given(repo.findProfile(BRUNO)).willReturn(Optional.of(new Profile("Bruno", null)));
		given(repo.findFlags(PLACE_ID, List.of(ANA, BRUNO)))
			.willReturn(List.of(new FlaggedPlace(BRUNO, place, new Flags(true, false, EARLIER, null))));

		PlaceView view = service.get(ANA, PLACE_ID);

		assertThat(view.mine()).isEqualTo(Flags.NONE);
		assertThat(view.partner().displayName()).isEqualTo("Bruno");
		assertThat(view.partnerFlags().favorite()).isTrue();
	}

	@Test
	void soloViewHasNoPartner() {
		Place place = new Place(PLACE_ID, PROVIDER, true);
		given(repo.findById(PLACE_ID)).willReturn(Optional.of(place));
		given(partners.partnerOf(ANA)).willReturn(Optional.empty());
		given(repo.findFlags(PLACE_ID, List.of(ANA))).willReturn(List.of());

		PlaceView view = service.get(ANA, PLACE_ID);

		assertThat(view.partner()).isNull();
		assertThat(view.partnerFlags()).isNull();
	}

	@Test
	void markersMergeMyFlagsWithThePartnersPerPlace() {
		Place shared = new Place(PLACE_ID, PROVIDER, true);
		Place mineOnly = new Place(UUID.randomUUID(), CLIENT, false);
		given(repo.findFlagsOfUserAndPartner(ANA)).willReturn(List.of(
				new FlaggedPlace(ANA, shared, new Flags(true, false, NOW, null)),
				new FlaggedPlace(BRUNO, shared, new Flags(false, true, null, NOW)),
				new FlaggedPlace(ANA, mineOnly, new Flags(false, true, null, NOW))));
		given(partners.partnerOf(ANA)).willReturn(Optional.of(BRUNO));
		given(repo.findProfile(BRUNO)).willReturn(Optional.of(new Profile("Bruno", "https://x/b.png")));

		MarkersView markers = service.markers(ANA);

		assertThat(markers.places()).hasSize(2);
		assertThat(markers.places().get(0).mine().favorite()).isTrue();
		assertThat(markers.places().get(0).partner().wantToGo()).isTrue();
		assertThat(markers.places().get(1).partner()).isEqualTo(Flags.NONE);
		assertThat(markers.partner().avatarUrl()).isEqualTo("https://x/b.png");
	}

}
