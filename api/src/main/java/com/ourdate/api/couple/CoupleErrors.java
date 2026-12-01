package com.ourdate.api.couple;

import com.ourdate.api.error.ApiException;
import org.springframework.http.HttpStatus;

/**
 * The couple feature's error codes ({@link ApiException#code()}). The web app maps each one to
 * friendly microcopy ({@code web/src/lib/couple.ts}).
 */
public final class CoupleErrors {

	public static final String NOT_IN_COUPLE = "not_in_couple";

	public static final String ALREADY_IN_COUPLE = "already_in_couple";

	public static final String ALREADY_IN_THIS_COUPLE = "already_in_this_couple";

	public static final String INVITE_NOT_FOUND = "invite_not_found";

	public static final String INVITE_EXPIRED = "invite_expired";

	public static final String COUPLE_FULL = "couple_full";

	private CoupleErrors() {
	}

	static ApiException notInCouple() {
		return new ApiException(HttpStatus.NOT_FOUND, NOT_IN_COUPLE, "You are not in a couple.");
	}

	static ApiException alreadyInCouple() {
		return new ApiException(HttpStatus.CONFLICT, ALREADY_IN_COUPLE, "Leave your current couple first.");
	}

	static ApiException alreadyInThisCouple() {
		return new ApiException(HttpStatus.CONFLICT, ALREADY_IN_THIS_COUPLE, "You are already in this couple.");
	}

	static ApiException inviteNotFound() {
		return new ApiException(HttpStatus.NOT_FOUND, INVITE_NOT_FOUND,
				"This invite code doesn't exist, was already used, or was replaced by a new one.");
	}

	static ApiException inviteExpired() {
		return new ApiException(HttpStatus.GONE, INVITE_EXPIRED, "This invite has expired. Ask for a new one.");
	}

	static ApiException coupleFull() {
		return new ApiException(HttpStatus.CONFLICT, COUPLE_FULL, "This couple already has two people.");
	}

}
