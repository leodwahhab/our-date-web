package com.ourdate.api.places.provider;

import java.util.List;
import java.util.Optional;

/**
 * Asks each {@link PlaceDetailsProvider} in turn until one knows the place. Each provider answers
 * empty for refs of other providers, so this routes a ref to the provider that issued it. Failures
 * are not skipped: a failing provider is the one that owns the ref.
 */
public class FirstMatchPlaceDetailsProvider implements PlaceDetailsProvider {

	private final List<PlaceDetailsProvider> providers;

	public FirstMatchPlaceDetailsProvider(List<PlaceDetailsProvider> providers) {
		if (providers.isEmpty()) {
			throw new IllegalArgumentException("At least one provider");
		}
		this.providers = List.copyOf(providers);
	}

	@Override
	public Optional<PlaceDetails> details(PlaceRef ref) {
		for (PlaceDetailsProvider provider : this.providers) {
			Optional<PlaceDetails> details = provider.details(ref);
			if (details.isPresent()) {
				return details;
			}
		}
		return Optional.empty();
	}

}
