package com.ourdate.api.visits;

import com.ourdate.api.error.ApiException;
import com.ourdate.api.places.PlaceErrors;
import org.springframework.http.HttpStatus;

/**
 * The visits feature's error codes ({@link ApiException#code()}). The web app maps each one to
 * microcopy ({@code web/src/lib/visits.ts}).
 */
public final class VisitErrors {

	/** The visit doesn't exist or the caller can't see it. */
	public static final String VISIT_NOT_FOUND = "visit_not_found";

	/** The caller can see the visit (the partner's joint visit) but only its owner can change it. */
	public static final String NOT_VISIT_OWNER = "not_visit_owner";

	/** "With my partner" needs a partner: the caller is solo or nobody joined their couple yet. */
	public static final String PARTNER_REQUIRED = "partner_required";

	/** {@code visitedOn} is not a real date (e.g. 2024-02-30). */
	public static final String INVALID_VISIT_DATE = "invalid_visit_date";

	/** {@code visitedOn} is in the future: visits are things that already happened. */
	public static final String VISIT_DATE_IN_FUTURE = "visit_date_in_future";

	/** Same code as the places feature. */
	public static final String PLACE_NOT_FOUND = PlaceErrors.PLACE_NOT_FOUND;

	private VisitErrors() {
	}

	static ApiException visitNotFound() {
		return new ApiException(HttpStatus.NOT_FOUND, VISIT_NOT_FOUND, "This visit doesn't exist.");
	}

	static ApiException notVisitOwner() {
		return new ApiException(HttpStatus.FORBIDDEN, NOT_VISIT_OWNER, "Only the person who logged a visit can change it.");
	}

	static ApiException partnerRequired() {
		return new ApiException(HttpStatus.CONFLICT, PARTNER_REQUIRED,
				"A visit with your partner needs a partner in your couple.");
	}

	static ApiException invalidVisitDate() {
		return new ApiException(HttpStatus.BAD_REQUEST, INVALID_VISIT_DATE, "This date doesn't exist.");
	}

	static ApiException visitDateInFuture() {
		return new ApiException(HttpStatus.BAD_REQUEST, VISIT_DATE_IN_FUTURE, "A visit can't be in the future.");
	}

	static ApiException placeNotFound() {
		return new ApiException(HttpStatus.NOT_FOUND, PLACE_NOT_FOUND, "This place doesn't exist.");
	}

}
