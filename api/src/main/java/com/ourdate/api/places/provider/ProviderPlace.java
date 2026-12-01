package com.ourdate.api.places.provider;

/**
 * A place as a provider describes it right now: the snapshot we store when a user first interacts
 * with it.
 *
 * @param address a one-line, human-readable address, or {@code null}
 */
public record ProviderPlace(PlaceRef ref, String name, LatLon location, PlaceCategory category, String address) {

}
