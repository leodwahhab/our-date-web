package com.ourdate.api.error;

import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Renders {@link ApiException} as a problem detail with a {@code code} property. */
@RestControllerAdvice
public class ApiExceptionHandler {

	public static final String CODE_PROPERTY = "code";

	@ExceptionHandler(ApiException.class)
	ResponseEntity<ProblemDetail> handle(ApiException ex) {
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(ex.status(), ex.getMessage());
		problem.setProperty(CODE_PROPERTY, ex.code());
		return ResponseEntity.status(ex.status()).body(problem);
	}

}
