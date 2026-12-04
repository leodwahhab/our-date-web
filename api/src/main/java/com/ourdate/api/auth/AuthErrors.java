package com.ourdate.api.auth;

import com.ourdate.api.error.ApiException;
import org.springframework.http.HttpStatus;

/** Sign-up and sign-in error codes ({@link ApiException#code()}). */
public final class AuthErrors {

	public static final String EMAIL_TAKEN = "email_taken";

	public static final String INVALID_CREDENTIALS = "invalid_credentials";

	public static final String TOO_MANY_ATTEMPTS = "too_many_attempts";

	public static final String PASSWORD_TOO_LONG = "password_too_long";

	private AuthErrors() {
	}

	static ApiException emailTaken() {
		return new ApiException(HttpStatus.CONFLICT, EMAIL_TAKEN, "An account with this email already exists.");
	}

	/** Same answer for an unknown email and a wrong password. */
	static ApiException invalidCredentials() {
		return new ApiException(HttpStatus.UNAUTHORIZED, INVALID_CREDENTIALS, "Wrong email or password.");
	}

	static ApiException tooManyAttempts() {
		return new ApiException(HttpStatus.TOO_MANY_REQUESTS, TOO_MANY_ATTEMPTS,
				"Too many failed sign-ins. Wait a few minutes and try again.");
	}

	static ApiException passwordTooLong() {
		return new ApiException(HttpStatus.BAD_REQUEST, PASSWORD_TOO_LONG,
				"Passwords can be at most " + AuthService.PASSWORD_MAX_BYTES + " bytes long.");
	}

}
