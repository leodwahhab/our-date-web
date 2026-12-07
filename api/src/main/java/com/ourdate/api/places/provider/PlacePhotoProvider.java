package com.ourdate.api.places.provider;

import java.util.Optional;

/** Turns a {@link PlacePhoto} reference into an image URL the browser can load. */
public interface PlacePhotoProvider {

	/**
	 * @param maxWidthPx the widest image needed
	 * @return a short-lived image URL (it carries no API key), or empty if the photo is gone
	 * @throws ProviderException if the provider fails
	 */
	Optional<String> photoUrl(PlacePhoto photo, int maxWidthPx);

}
