package com.ourdate.api.places.provider;

/**
 * Identifies a place at a provider, e.g. {@code ("osm", "N2576273169")}. The pair is stable for
 * the provider and is what our {@code place} table is keyed on.
 */
public record PlaceRef(String provider, String providerId) {

	public PlaceRef {
		if (provider == null || provider.isBlank() || providerId == null || providerId.isBlank()) {
			throw new IllegalArgumentException("provider and providerId are required");
		}
	}

}
