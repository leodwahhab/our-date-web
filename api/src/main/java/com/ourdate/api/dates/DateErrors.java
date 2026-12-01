package com.ourdate.api.dates;

import com.ourdate.api.error.ApiException;
import com.ourdate.api.places.PlaceErrors;
import com.ourdate.api.visits.VisitErrors;
import org.springframework.http.HttpStatus;

/**
 * The dates feature's error codes ({@link ApiException#code()}). The web app maps each one to
 * microcopy ({@code web/src/lib/dates.ts}).
 */
public final class DateErrors {

	/** The date doesn't exist or the caller can't see it (not theirs, not their couple's). */
	public static final String DATE_NOT_FOUND = "date_not_found";

	/** The date is done or cancelled: its plan can't change any more (it can still be deleted). */
	public static final String DATE_CLOSED = "date_closed";

	/** "Did this happen?" is only asked once the date's time has passed. */
	public static final String DATE_NOT_STARTED = "date_not_started";

	/** Confirming a cancelled date. */
	public static final String DATE_CANCELLED = "date_cancelled";

	/** Cancelling a date that was already confirmed. */
	public static final String DATE_ALREADY_DONE = "date_already_done";

	/** A date has at most {@link DateService#MAX_STOPS} stops. */
	public static final String TOO_MANY_STOPS = "too_many_stops";

	/** The confirmed day is not the date's day (one day of slack for time zones). */
	public static final String INVALID_VISIT_DATE = VisitErrors.INVALID_VISIT_DATE;

	/** A stop's place doesn't exist. Same code as the places feature. */
	public static final String PLACE_NOT_FOUND = PlaceErrors.PLACE_NOT_FOUND;

	private DateErrors() {
	}

	static ApiException dateNotFound() {
		return new ApiException(HttpStatus.NOT_FOUND, DATE_NOT_FOUND, "This date doesn't exist.");
	}

	static ApiException dateClosed() {
		return new ApiException(HttpStatus.CONFLICT, DATE_CLOSED, "This date is done or cancelled.");
	}

	static ApiException dateNotStarted() {
		return new ApiException(HttpStatus.CONFLICT, DATE_NOT_STARTED, "This date hasn't happened yet.");
	}

	static ApiException dateCancelled() {
		return new ApiException(HttpStatus.CONFLICT, DATE_CANCELLED, "This date was cancelled.");
	}

	static ApiException dateAlreadyDone() {
		return new ApiException(HttpStatus.CONFLICT, DATE_ALREADY_DONE, "This date already happened.");
	}

	static ApiException tooManyStops() {
		return new ApiException(HttpStatus.CONFLICT, TOO_MANY_STOPS,
				"A date has at most " + DateService.MAX_STOPS + " stops.");
	}

	static ApiException invalidVisitDate() {
		return new ApiException(HttpStatus.BAD_REQUEST, INVALID_VISIT_DATE, "That isn't the day of this date.");
	}

	static ApiException placeNotFound() {
		return new ApiException(HttpStatus.NOT_FOUND, PLACE_NOT_FOUND, "This place doesn't exist.");
	}

}
