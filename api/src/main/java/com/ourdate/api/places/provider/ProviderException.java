package com.ourdate.api.places.provider;

/**
 * The provider could not be reached, timed out, rate-limited us or answered something unusable.
 * Providers whose requests carry an API key in the URL throw it without a cause, so neither the
 * message nor {@link #reason()} can contain the key.
 */
public class ProviderException extends RuntimeException {

	public ProviderException(String message, Throwable cause) {
		super(message, cause);
	}

	public ProviderException(String message) {
		super(message);
	}

	/**
	 * Why it failed, for logs: the message, plus the root cause when there is one, e.g.
	 * {@code Overpass query failed: HttpTimeoutException: request timed out}.
	 */
	public String reason() {
		Throwable root = getCause();
		if (root == null) {
			return getMessage();
		}
		while (root.getCause() != null && root.getCause() != root) {
			root = root.getCause();
		}
		String detail = root.getMessage();
		return getMessage() + ": " + root.getClass().getSimpleName() + (detail == null ? "" : ": " + detail);
	}

}
