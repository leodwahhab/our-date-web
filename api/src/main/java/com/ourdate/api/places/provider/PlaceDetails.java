package com.ourdate.api.places.provider;

/**
 * More about one place. Optional fields are {@code null} when the provider doesn't know them.
 */
public record PlaceDetails(ProviderPlace place, String website, String phone, String openingHours) {

}
