package com.ourdate.api.places.provider;

import java.util.Optional;

/** Looks one place up by its provider reference. */
public interface PlaceDetailsProvider {

	/**
	 * @return the place, or empty if the provider doesn't know it (or the ref belongs to another
	 * provider)
	 * @throws ProviderException if the provider fails
	 */
	Optional<PlaceDetails> details(PlaceRef ref);

}
