package com.ourdate.api.places.provider;

/** The provider could not be reached, timed out, rate-limited us or answered something unusable. */
public class ProviderException extends RuntimeException {

	public ProviderException(String message, Throwable cause) {
		super(message, cause);
	}

	public ProviderException(String message) {
		super(message);
	}

}
