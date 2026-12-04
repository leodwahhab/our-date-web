package com.ourdate.api.places.provider;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Asks each {@link PoiProvider} in turn; the first that answers wins. */
public class FallbackPoiProvider implements PoiProvider {

	private static final Logger log = LoggerFactory.getLogger(FallbackPoiProvider.class);

	private final List<PoiProvider> providers;

	public FallbackPoiProvider(List<PoiProvider> providers) {
		if (providers.isEmpty()) {
			throw new IllegalArgumentException("At least one provider");
		}
		this.providers = List.copyOf(providers);
	}

	@Override
	public List<ProviderPlace> findPois(BoundingBox box, PlaceCategory category, int limit) {
		ProviderException last = null;
		for (PoiProvider provider : this.providers) {
			try {
				return provider.findPois(box, category, limit);
			}
			catch (ProviderException ex) {
				log.warn("{} failed: {}", provider.getClass().getSimpleName(), ex.getMessage());
				last = ex;
			}
		}
		throw last;
	}

}
