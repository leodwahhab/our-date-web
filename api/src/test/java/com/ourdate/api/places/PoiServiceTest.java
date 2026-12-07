package com.ourdate.api.places;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import java.time.Duration;
import java.util.List;

import com.ourdate.api.error.ApiException;
import com.ourdate.api.places.provider.BoundingBox;
import com.ourdate.api.places.provider.LatLon;
import com.ourdate.api.places.provider.PlaceCategory;
import com.ourdate.api.places.provider.PlaceRef;
import com.ourdate.api.places.provider.PoiProvider;
import com.ourdate.api.places.provider.ProviderException;
import com.ourdate.api.places.provider.ProviderPlace;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/** POI tiling and the Caffeine cache (the real cache manager from {@link PlacesCacheConfig}). */
class PoiServiceTest {

	PoiProvider provider = mock(PoiProvider.class);

	PoiService service = new PoiService(provider, new PlacesCacheConfig().cacheManager(Duration.ofHours(1)));

	static ProviderPlace cafe(String id, double lat, double lon) {
		return new ProviderPlace(new PlaceRef("osm", id), "Cafe " + id, new LatLon(lat, lon), PlaceCategory.CAFE,
				null);
	}

	// Tiles are 0.02°: this box lies inside tile x=-2333 (lon -46.66..-46.64), y=-1179 (lat -23.58..-23.56).
	static final BoundingBox SMALL = new BoundingBox(-23.575, -46.655, -23.565, -46.645);

	@Test
	void fetchesOnceThenServesFromTheCache() {
		given(provider.findPois(any(), eq(PlaceCategory.CAFE), anyInt()))
			.willReturn(List.of(cafe("N1", -23.57, -46.65), cafe("N2", -23.579, -46.659)));

		var first = service.findPois(SMALL, PlaceCategory.CAFE);
		var second = service.findPois(SMALL, PlaceCategory.CAFE);

		verify(provider, times(1)).findPois(any(), eq(PlaceCategory.CAFE), eq(PoiService.PROVIDER_LIMIT));
		// N2 is in the same tile but outside the requested box.
		assertThat(first.pois()).extracting(p -> p.ref().providerId()).containsExactly("N1");
		assertThat(second).isEqualTo(first);
		assertThat(first.truncated()).isFalse();
	}

	@Test
	void queriesTheWholeTileSoNearbyRequestsHitTheCache() {
		given(provider.findPois(any(), any(), anyInt())).willReturn(List.of(cafe("N2", -23.579, -46.659)));

		service.findPois(SMALL, PlaceCategory.CAFE);
		var nearby = service.findPois(new BoundingBox(-23.579, -46.659, -23.575, -46.655), PlaceCategory.CAFE);

		ArgumentCaptor<BoundingBox> box = ArgumentCaptor.forClass(BoundingBox.class);
		verify(provider).findPois(box.capture(), eq(PlaceCategory.CAFE), anyInt());
		verifyNoMoreInteractions(provider);
		assertThat(box.getValue().south()).isCloseTo(-23.58, org.assertj.core.data.Offset.offset(1e-9));
		assertThat(box.getValue().north()).isCloseTo(-23.56, org.assertj.core.data.Offset.offset(1e-9));
		assertThat(nearby.pois()).extracting(p -> p.ref().providerId()).containsExactly("N2");
	}

	@Test
	void panningFetchesOnlyTheNewTiles() {
		given(provider.findPois(any(), any(), anyInt())).willReturn(List.of());

		service.findPois(SMALL, PlaceCategory.CAFE);
		// One tile further east, overlapping the first tile.
		service.findPois(new BoundingBox(-23.575, -46.645, -23.565, -46.625), PlaceCategory.CAFE);

		ArgumentCaptor<BoundingBox> box = ArgumentCaptor.forClass(BoundingBox.class);
		verify(provider, times(2)).findPois(box.capture(), any(), anyInt());
		BoundingBox second = box.getAllValues().get(1);
		assertThat(second.west()).isCloseTo(-46.64, org.assertj.core.data.Offset.offset(1e-9));
		assertThat(second.east()).isCloseTo(-46.62, org.assertj.core.data.Offset.offset(1e-9));
	}

	@Test
	void cachesPerCategory() {
		given(provider.findPois(any(), any(), anyInt())).willReturn(List.of());

		service.findPois(SMALL, PlaceCategory.CAFE);
		service.findPois(SMALL, PlaceCategory.BAR);

		verify(provider).findPois(any(), eq(PlaceCategory.CAFE), anyInt());
		verify(provider).findPois(any(), eq(PlaceCategory.BAR), anyInt());
	}

	@Test
	void failsFastRightAfterAFailureWithoutCachingAnEmptyTile() {
		given(provider.findPois(any(), any(), anyInt())).willThrow(new ProviderException("busy"));

		for (int i = 0; i < 2; i++) {
			assertThatThrownBy(() -> service.findPois(SMALL, PlaceCategory.CAFE)).isInstanceOf(ApiException.class)
				.extracting("code")
				.isEqualTo(PlaceErrors.PLACES_UNAVAILABLE);
		}

		// The second request didn't reach the provider (the failure is remembered for a minute).
		verify(provider, times(1)).findPois(any(), any(), anyInt());
	}

	@Test
	void rejectsLargeAreasAndOther() {
		assertThatThrownBy(() -> service.findPois(new BoundingBox(-24, -47, -23, -46), PlaceCategory.CAFE))
			.extracting("code")
			.isEqualTo(PlaceErrors.AREA_TOO_LARGE);
		assertThatThrownBy(() -> service.findPois(SMALL, PlaceCategory.OTHER)).extracting("code")
			.isEqualTo(PlaceErrors.UNSUPPORTED_CATEGORY);
		verifyNoMoreInteractions(provider);
	}


	@Test
	void theGoogleMapGetsAFreshUncachedAnswerFromTheGoogleChain() {
		PoiProvider google = mock(PoiProvider.class);
		PoiService both = new PoiService(new com.ourdate.api.places.provider.PoiSources(provider, google),
				new PlacesCacheConfig().cacheManager(Duration.ofHours(1)));
		ProviderPlace g = new ProviderPlace(new PlaceRef("google", "ChIJ1"), "G", new LatLon(-23.57, -46.65),
				PlaceCategory.CAFE, null);
		given(google.findPois(eq(SMALL), eq(PlaceCategory.CAFE), anyInt())).willReturn(List.of(g));

		assertThat(both.findPois(SMALL, PlaceCategory.CAFE, true).pois()).containsExactly(g);
		assertThat(both.findPois(SMALL, PlaceCategory.CAFE, true).pois()).containsExactly(g);

		verify(google, times(2)).findPois(eq(SMALL), eq(PlaceCategory.CAFE), anyInt());
		verifyNoMoreInteractions(provider);
	}

	@Test
	void theOsmMapNeverGetsTheGoogleChain() {
		PoiProvider google = mock(PoiProvider.class);
		PoiService both = new PoiService(new com.ourdate.api.places.provider.PoiSources(provider, google),
				new PlacesCacheConfig().cacheManager(Duration.ofHours(1)));
		given(provider.findPois(any(), any(), anyInt())).willReturn(List.of(cafe("N1", -23.57, -46.65)));

		both.findPois(SMALL, PlaceCategory.CAFE, false);

		verifyNoMoreInteractions(google);
	}

	@Test
	void theGoogleMapFallsBackToTheCachedOsmChainWithoutGoogle() {
		given(provider.findPois(any(), any(), anyInt())).willReturn(List.of(cafe("N1", -23.57, -46.65)));

		service.findPois(SMALL, PlaceCategory.CAFE, true);
		service.findPois(SMALL, PlaceCategory.CAFE, true);

		verify(provider, times(1)).findPois(any(), any(), anyInt());
	}

	@Test
	void googleChainFailuresAreUnavailable() {
		PoiProvider google = mock(PoiProvider.class);
		PoiService both = new PoiService(new com.ourdate.api.places.provider.PoiSources(provider, google),
				new PlacesCacheConfig().cacheManager(Duration.ofHours(1)));
		given(google.findPois(any(), any(), anyInt())).willThrow(new ProviderException("down"));

		assertThatThrownBy(() -> both.findPois(SMALL, PlaceCategory.CAFE, true)).isInstanceOf(ApiException.class);
	}

}
