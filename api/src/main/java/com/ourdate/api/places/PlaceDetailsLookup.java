package com.ourdate.api.places;

import java.util.Optional;

import com.ourdate.api.places.provider.PlaceDetails;
import com.ourdate.api.places.provider.PlaceDetailsProvider;
import com.ourdate.api.places.provider.PlaceRef;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

/**
 * {@link PlaceDetailsProvider} with a cache. Failures are not cached, and neither are Google's
 * answers (its terms don't allow keeping place content).
 */
@Component
class PlaceDetailsLookup {

	private final PlaceDetailsProvider provider;

	PlaceDetailsLookup(PlaceDetailsProvider provider) {
		this.provider = provider;
	}

	/** @throws com.ourdate.api.places.provider.ProviderException if the provider fails */
	@Cacheable(cacheNames = PlacesCacheConfig.PLACE_DETAILS, condition = "!'google'.equals(#a0.provider())")
	public Optional<PlaceDetails> find(PlaceRef ref) {
		return this.provider.details(ref);
	}

}
