package com.ourdate.api.places;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import java.util.List;
import java.util.Optional;

import com.ourdate.api.error.ApiException;
import com.ourdate.api.places.provider.LatLon;
import com.ourdate.api.places.provider.PlaceCategory;
import com.ourdate.api.places.provider.PlaceDetails;
import com.ourdate.api.places.provider.PlacePhoto;
import com.ourdate.api.places.provider.PlacePhotoProvider;
import com.ourdate.api.places.provider.PlaceRef;
import com.ourdate.api.places.provider.ProviderChainConfig.PlacePhotos;
import com.ourdate.api.places.provider.ProviderException;
import com.ourdate.api.places.provider.ProviderPlace;
import org.junit.jupiter.api.Test;

class PlaceInfoServiceTest {

	static final PlaceRef REF = new PlaceRef("google", "ChIJabc");

	static final PlacePhoto PHOTO = new PlacePhoto("places/ChIJabc/photos/p1",
			List.of(new PlacePhoto.Author("Ana", "https://maps.google.com/ana")));

	static final PlaceDetails DETAILS = new PlaceDetails(
			new ProviderPlace(REF, "Bar B", new LatLon(-23.57, -46.65), PlaceCategory.BAR, null), "https://bar.example",
			"(11) 1234-5678", "Monday: Closed", 4.6, 1234, PHOTO);

	PlaceDetailsLookup details = mock(PlaceDetailsLookup.class);

	PlacePhotoProvider photos = mock(PlacePhotoProvider.class);

	PlaceInfoService service = new PlaceInfoService(details, new PlacePhotos(Optional.of(photos)));

	@Test
	void combinesDetailsAndThePhotoUrl() {
		given(details.find(REF)).willReturn(Optional.of(DETAILS));
		given(photos.photoUrl(PHOTO, PlaceInfoService.PHOTO_WIDTH)).willReturn(Optional.of("https://img/x"));

		var info = service.find(REF);

		assertThat(info.provider()).isEqualTo("google");
		assertThat(info.rating()).isEqualTo(4.6);
		assertThat(info.ratingCount()).isEqualTo(1234);
		assertThat(info.website()).isEqualTo("https://bar.example");
		assertThat(info.photo().url()).isEqualTo("https://img/x");
		assertThat(info.photo().authors()).extracting(PlacePhoto.Author::displayName).containsExactly("Ana");
	}

	@Test
	void aFailingPhotoLeavesTheRest() {
		given(details.find(REF)).willReturn(Optional.of(DETAILS));
		given(photos.photoUrl(any(), anyInt())).willThrow(new ProviderException("budget"));

		var info = service.find(REF);

		assertThat(info.photo()).isNull();
		assertThat(info.rating()).isEqualTo(4.6);
	}

	@Test
	void noPhotoProviderNoPhoto() {
		given(details.find(REF)).willReturn(Optional.of(DETAILS));

		assertThat(new PlaceInfoService(details, new PlacePhotos(Optional.empty())).find(REF).photo()).isNull();
	}

	@Test
	void unknownPlacesAreNotFoundAndFailuresUnavailable() {
		given(details.find(REF)).willReturn(Optional.empty());
		assertThatThrownBy(() -> service.find(REF)).isInstanceOfSatisfying(ApiException.class,
				ex -> assertThat(ex.code()).isEqualTo(PlaceErrors.PLACE_NOT_FOUND));

		given(details.find(REF)).willThrow(new ProviderException("down"));
		assertThatThrownBy(() -> service.find(REF)).isInstanceOfSatisfying(ApiException.class,
				ex -> assertThat(ex.code()).isEqualTo(PlaceErrors.PLACES_UNAVAILABLE));
	}

}
