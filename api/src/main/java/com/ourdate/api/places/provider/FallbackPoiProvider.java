package com.ourdate.api.places.provider;

import java.util.List;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Asks each {@link PoiProvider} in turn; the first that answers wins.
 *
 * <p>
 * Logs every request: at INFO the provider that answered and its place in the chain, at WARN each
 * provider that failed, why (the {@link ProviderException} message), and which provider is tried
 * next, and a WARN when every provider failed. The request's coordinates are logged at DEBUG only.
 */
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
		int size = this.providers.size();
		log.debug("POIs {} in {}: chain {}", category, box, this);
		ProviderException last = null;
		for (int i = 0; i < size; i++) {
			PoiProvider provider = this.providers.get(i);
			String current = name(provider) + " (" + (i + 1) + "/" + size + ")";
			long start = System.nanoTime();
			try {
				List<ProviderPlace> found = provider.findPois(box, category, limit);
				log.info("POIs {}: {} answered with {} places in {} ms{}", category, current, found.size(),
						elapsedMs(start), i > 0 ? " (fallback after " + i + " failed)" : "");
				return found;
			}
			catch (ProviderException ex) {
				String next = i + 1 < size ? "trying " + name(this.providers.get(i + 1)) + " next"
						: "no provider left";
				log.warn("POIs {}: {} failed after {} ms: {}; {}", category, current, elapsedMs(start),
						ex.reason(), next);
				last = ex;
			}
		}
		log.warn("POIs {}: every provider failed ({}); the map gets places_unavailable", category, this);
		throw last;
	}

	/** The chain, e.g. {@code Google → Geoapify → Overpass}. */
	@Override
	public String toString() {
		return this.providers.stream().map(FallbackPoiProvider::name).collect(Collectors.joining(" → "));
	}

	/** A short provider name for logs: {@code GeoapifyPoiProvider} becomes {@code Geoapify}. */
	static String name(Object provider) {
		String name = provider.getClass().getSimpleName();
		for (String suffix : List.of("PoiProvider", "PlacesProvider", "Provider")) {
			if (name.endsWith(suffix) && name.length() > suffix.length()) {
				return name.substring(0, name.length() - suffix.length());
			}
		}
		return name;
	}

	private static long elapsedMs(long start) {
		return (System.nanoTime() - start) / 1_000_000;
	}

}
