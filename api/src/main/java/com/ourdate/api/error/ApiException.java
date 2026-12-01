package com.ourdate.api.error;

import org.springframework.http.HttpStatus;

/**
 * An expected failure the client can act on. Rendered by {@link ApiExceptionHandler} as an RFC 9457
 * problem ({@code application/problem+json}) with a stable, machine-readable {@code code}:
 *
 * <pre>{@code
 * { "status": 409, "title": "Conflict", "code": "already_in_couple",
 *   "detail": "Leave your current couple first." }
 * }</pre>
 *
 * The web app maps {@code code} to its own microcopy; {@code detail} is a plain-English fallback.
 * Codes are snake_case and never change meaning once shipped. Throw it from services; it rolls back
 * the surrounding transaction like any runtime exception.
 */
public class ApiException extends RuntimeException {

	private final HttpStatus status;

	private final String code;

	public ApiException(HttpStatus status, String code, String detail) {
		super(detail);
		this.status = status;
		this.code = code;
	}

	public HttpStatus status() {
		return this.status;
	}

	public String code() {
		return this.code;
	}

}
