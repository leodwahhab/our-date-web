package com.ourdate.api.places.provider;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Asks each {@link PlaceDetailsProvider} in turn until one knows the place. Each provider answers
 * empty for refs of other providers, so this routes a ref to the provider that issued it. Failures
 * are not skipped: a failing provider is the one that owns the ref.
 *
 * <p>
 * Logs every lookup: at INFO the provider that answered (or that none knows the place), at WARN a
 * provider that failed and why. Providers that pass because the ref isn't theirs are logged at
 * DEBUG.
 */
public class FirstMatchPlaceDetailsProvider implements PlaceDetailsProvider {

	private static final Logger log = LoggerFactory.getLogger(FirstMatchPlaceDetailsProvider.class);

	private final List<PlaceDetailsProvider> providers;

	public FirstMatchPlaceDetailsProvider(List<PlaceDetailsProvider> providers) {
		if (providers.isEmpty()) {
			throw new IllegalArgumentException("At least one provider");
		}
		this.providers = List.copyOf(providers);
	}

	@Override
	public Optional<PlaceDetails> details(PlaceRef ref) {
		int size = this.providers.size();
		for (int i = 0; i < size; i++) {
			PlaceDetailsProvider provider = this.providers.get(i);
			String current = FallbackPoiProvider.name(provider) + " (" + (i + 1) + "/" + size + ")";
			long start = System.nanoTime();
			Optional<PlaceDetails> details;
			try {
				details = provider.details(ref);
			}
			catch (ProviderException ex) {
				log.warn("Details {}: {} failed after {} ms: {}", ref, current, elapsedMs(start), ex.reason());
				throw ex;
			}
			if (details.isPresent()) {
				log.info("Details {}: {} answered in {} ms", ref, current, elapsedMs(start));
				return details;
			}
			log.debug("Details {}: {} doesn't know it", ref, current);
		}
		log.info("Details {}: no provider knows it ({})", ref, this);
		return Optional.empty();
	}

	/** The providers in order, e.g. {@code Overpass, Google}. */
	@Override
	public String toString() {
		return this.providers.stream().map(FallbackPoiProvider::name).collect(Collectors.joining(", "));
	}

	private static long elapsedMs(long start) {
		return (System.nanoTime() - start) / 1_000_000;
	}

}
