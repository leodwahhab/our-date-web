package com.ourdate.api.places.provider;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpTimeoutException;

import org.junit.jupiter.api.Test;
import org.springframework.web.client.ResourceAccessException;

class ProviderExceptionTest {

	@Test
	void theReasonIsTheMessageWithoutACause() {
		assertThat(new ProviderException("Google Nearby Search failed (HTTP 429)").reason())
			.isEqualTo("Google Nearby Search failed (HTTP 429)");
	}

	@Test
	void theReasonAddsTheRootCause() {
		ProviderException ex = new ProviderException("Overpass query failed",
				new ResourceAccessException("I/O error", new HttpTimeoutException("request timed out")));

		assertThat(ex.reason()).isEqualTo("Overpass query failed: HttpTimeoutException: request timed out");
	}

}
