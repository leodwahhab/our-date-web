package com.ourdate.api.places.provider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

class FirstMatchPlaceDetailsProviderTest {

	static final PlaceRef REF = new PlaceRef("google", "ChIJabc");

	static final PlaceDetails DETAILS = new PlaceDetails(
			new ProviderPlace(REF, "A", new LatLon(0, 0), PlaceCategory.CAFE, null), null, null, null);

	PlaceDetailsProvider first = mock(PlaceDetailsProvider.class);

	PlaceDetailsProvider second = mock(PlaceDetailsProvider.class);

	FirstMatchPlaceDetailsProvider provider = new FirstMatchPlaceDetailsProvider(List.of(first, second));

	@Test
	void asksTheNextProviderWhenOneDoesNotKnowThePlace() {
		given(first.details(REF)).willReturn(Optional.empty());
		given(second.details(REF)).willReturn(Optional.of(DETAILS));

		assertThat(provider.details(REF)).contains(DETAILS);
	}

	@Test
	void stopsAtTheFirstMatch() {
		given(first.details(REF)).willReturn(Optional.of(DETAILS));

		assertThat(provider.details(REF)).contains(DETAILS);
		verifyNoInteractions(second);
	}

	@Test
	void emptyWhenNoProviderKnowsIt() {
		given(first.details(REF)).willReturn(Optional.empty());
		given(second.details(REF)).willReturn(Optional.empty());

		assertThat(provider.details(REF)).isEmpty();
	}

}
