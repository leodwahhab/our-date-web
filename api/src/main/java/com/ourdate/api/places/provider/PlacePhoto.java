package com.ourdate.api.places.provider;

import java.util.List;

/**
 * A provider's reference to one photo of a place, and who took it. The authors must be credited
 * wherever the photo is shown.
 *
 * @param name the provider's photo reference (opaque)
 */
public record PlacePhoto(String name, List<Author> authors) {

	/** @param uri the author's profile, or {@code null} */
	public record Author(String displayName, String uri) {
	}

	public PlacePhoto {
		authors = authors == null ? List.of() : List.copyOf(authors);
	}

}
