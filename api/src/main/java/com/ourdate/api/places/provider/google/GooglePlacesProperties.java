package com.ourdate.api.places.provider.google;

import java.time.Duration;
import java.util.Map;

import com.ourdate.api.places.provider.google.GoogleUsageGuard.Sku;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

/**
 * Google Places API (New), bound from {@code ourdate.places.google}. Optional: without an API key
 * Google is not used.
 *
 * <p>
 * The daily budgets default to a little under Google's free monthly usage divided by 31 (Nearby
 * Search Pro 5,000; Place Details Enterprise 1,000; photos about 1,000), so a month of normal use
 * stays free. Raise them deliberately.
 *
 * @param apiKey the Google Maps Platform key, restricted to the Places API (New). Server-side only:
 * never sent to the browser or logged.
 * @param url the Places API base URL
 * @param timeout connect and read timeout
 * @param searchesPerDay Nearby Search calls allowed per day (per instance)
 * @param detailsPerDay Place Details calls allowed per day (per instance)
 * @param photosPerDay photo calls allowed per day (per instance)
 */
@ConfigurationProperties(prefix = "ourdate.places.google")
public record GooglePlacesProperties(String apiKey, String url, Duration timeout, Integer searchesPerDay,
		Integer detailsPerDay, Integer photosPerDay) {

	public static final String DEFAULT_URL = "https://places.googleapis.com/v1";

	public GooglePlacesProperties {
		url = StringUtils.hasText(url) ? url : DEFAULT_URL;
		timeout = timeout != null ? timeout : Duration.ofSeconds(10);
		searchesPerDay = searchesPerDay != null ? searchesPerDay : 150;
		detailsPerDay = detailsPerDay != null ? detailsPerDay : 30;
		photosPerDay = photosPerDay != null ? photosPerDay : 30;
	}

	Map<Sku, Integer> dailyLimits() {
		return Map.of(Sku.NEARBY_SEARCH, this.searchesPerDay, Sku.PLACE_DETAILS, this.detailsPerDay, Sku.PLACE_PHOTO,
				this.photosPerDay);
	}

}
