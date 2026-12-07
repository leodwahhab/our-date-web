package com.ourdate.api.places.provider;

/**
 * More about one place. Optional fields are {@code null} when the provider doesn't know them.
 *
 * @param rating average user rating, 1.0 to 5.0
 * @param ratingCount how many ratings the average is made of
 * @param photo one photo of the place, to fetch with {@link PlacePhotoProvider}
 */
public record PlaceDetails(ProviderPlace place, String website, String phone, String openingHours, Double rating,
		Integer ratingCount, PlacePhoto photo) {

	public PlaceDetails(ProviderPlace place, String website, String phone, String openingHours) {
		this(place, website, phone, openingHours, null, null, null);
	}

}
