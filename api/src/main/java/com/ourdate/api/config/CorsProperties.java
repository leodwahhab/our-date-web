package com.ourdate.api.config;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Browser origins allowed to call the API. Bound from {@code ourdate.cors.allowed-origins}
 * (comma-separated when set through the {@code CORS_ALLOWED_ORIGINS} env var).
 */
@ConfigurationProperties(prefix = "ourdate.cors")
public record CorsProperties(List<String> allowedOrigins) {

	public CorsProperties {
		allowedOrigins = allowedOrigins == null ? List.of() : List.copyOf(allowedOrigins);
	}

}
