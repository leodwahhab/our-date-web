package com.ourdate.api.places.provider.osm;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

/**
 * Geoapify Places, bound from {@code ourdate.places.geoapify}. Optional: without an API key the
 * app uses Overpass only.
 *
 * @param apiKey the Geoapify API key. Server-side only: never sent to the browser or logged.
 * @param url the Places endpoint
 */
@ConfigurationProperties(prefix = "ourdate.places.geoapify")
public record GeoapifyProperties(String apiKey, String url) {

	public static final String DEFAULT_URL = "https://api.geoapify.com/v2/places";

	public GeoapifyProperties {
		url = StringUtils.hasText(url) ? url : DEFAULT_URL;
	}

}
