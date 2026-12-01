package com.ourdate.api.places;

import com.ourdate.api.error.ApiException;
import org.springframework.http.HttpStatus;

/**
 * The places feature's error codes ({@link ApiException#code()}). The web app maps each one to
 * microcopy ({@code web/src/lib/places.ts}).
 */
public final class PlaceErrors {

	public static final String INVALID_AREA = "invalid_area";

	public static final String AREA_TOO_LARGE = "area_too_large";

	public static final String UNSUPPORTED_CATEGORY = "unsupported_category";

	public static final String PLACES_UNAVAILABLE = "places_unavailable";

	public static final String ROUTE_MODE_UNSUPPORTED = "route_mode_unsupported";

	public static final String ROUTE_NOT_FOUND = "route_not_found";

	public static final String PLACE_NOT_FOUND = "place_not_found";

	public static final String INVALID_PLACE = "invalid_place";

	private PlaceErrors() {
	}

	static ApiException invalidArea() {
		return new ApiException(HttpStatus.BAD_REQUEST, INVALID_AREA,
				"The area must have south <= north and west <= east, within valid coordinates.");
	}

	static ApiException areaTooLarge() {
		return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, AREA_TOO_LARGE, "Zoom in to see places here.");
	}

	static ApiException unsupportedCategory() {
		return new ApiException(HttpStatus.BAD_REQUEST, UNSUPPORTED_CATEGORY, "Pick one of the map categories.");
	}

	static ApiException placesUnavailable() {
		return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, PLACES_UNAVAILABLE,
				"The map data service is busy or unreachable. Try again in a moment.");
	}

	static ApiException routeModeUnsupported() {
		return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, ROUTE_MODE_UNSUPPORTED,
				"This travel mode isn't available.");
	}

	static ApiException routeNotFound() {
		return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, ROUTE_NOT_FOUND,
				"We couldn't find a route between these places.");
	}

	static ApiException placeNotFound() {
		return new ApiException(HttpStatus.NOT_FOUND, PLACE_NOT_FOUND, "This place doesn't exist.");
	}

	static ApiException invalidPlace() {
		return new ApiException(HttpStatus.BAD_REQUEST, INVALID_PLACE, "The place reference is not valid.");
	}

}
