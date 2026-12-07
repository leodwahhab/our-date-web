package com.ourdate.api.places.provider.google;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

/**
 * Google Places API (New), bound from {@code ourdate.places.google}. Optional: without an API key
 * Google is not used.
 *
 * @param apiKey the Google Maps Platform key, restricted to the Places API (New). Server-side only:
 * never sent to the browser or logged.
 * @param url the Places API base URL
 * @param timeout connect and read timeout
 */
@ConfigurationProperties(prefix = "ourdate.places.google")
public record GooglePlacesProperties(String apiKey, String url, Duration timeout) {

	public static final String DEFAULT_URL = "https://places.googleapis.com/v1";

	public GooglePlacesProperties {
		url = StringUtils.hasText(url) ? url : DEFAULT_URL;
		timeout = timeout != null ? timeout : Duration.ofSeconds(10);
	}

}
