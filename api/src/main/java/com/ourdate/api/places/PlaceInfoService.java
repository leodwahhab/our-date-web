package com.ourdate.api.places;

import java.util.List;

import com.ourdate.api.places.provider.PlaceDetails;
import com.ourdate.api.places.provider.PlacePhoto;
import com.ourdate.api.places.provider.PlaceRef;
import com.ourdate.api.places.provider.ProviderChainConfig.PlacePhotos;
import com.ourdate.api.places.provider.ProviderException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * What the place sheet shows beyond the name: rating, a photo, website, phone and hours, looked up
 * live at the provider when someone opens a place. Nothing is stored.
 */
@Service
public class PlaceInfoService {

	private static final Logger log = LoggerFactory.getLogger(PlaceInfoService.class);

	/** Wide enough for the sheet on a high-density phone screen. */
	static final int PHOTO_WIDTH = 800;

	/** @param url a short-lived image URL; credit {@code authors} wherever it is shown */
	public record Photo(String url, List<PlacePhoto.Author> authors) {
	}

	/** Every field is {@code null} when the provider doesn't know it. */
	public record PlaceInfo(String provider, Double rating, Integer ratingCount, String website, String phone,
			String openingHours, Photo photo) {
	}

	private final PlaceDetailsLookup details;

	private final PlacePhotos photos;

	PlaceInfoService(PlaceDetailsLookup details, PlacePhotos photos) {
		this.details = details;
		this.photos = photos;
	}

	/**
	 * @throws com.ourdate.api.error.ApiException {@code place_not_found} or
	 * {@code places_unavailable}
	 */
	public PlaceInfo find(PlaceRef ref) {
		PlaceDetails found;
		try {
			found = this.details.find(ref).orElseThrow(PlaceErrors::placeNotFound);
		}
		catch (ProviderException ex) {
			log.warn("Details lookup failed for {}: {}", ref, ex.reason());
			throw PlaceErrors.placesUnavailable();
		}
		return new PlaceInfo(ref.provider(), found.rating(), found.ratingCount(), found.website(), found.phone(),
				found.openingHours(), photo(found.photo()));
	}

	/** A missing or failing photo leaves the sheet without one; it never fails the lookup. */
	private Photo photo(PlacePhoto photo) {
		if (photo == null || this.photos.provider().isEmpty()) {
			return null;
		}
		try {
			return this.photos.provider()
				.get()
				.photoUrl(photo, PHOTO_WIDTH)
				.map(url -> new Photo(url, photo.authors()))
				.orElse(null);
		}
		catch (ProviderException ex) {
			log.info("Photo lookup failed: {}", ex.reason());
			return null;
		}
	}

}
