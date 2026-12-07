package com.ourdate.api.places.provider.osm;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.ourdate.api.places.provider.BoundingBox;
import com.ourdate.api.places.provider.LatLon;
import com.ourdate.api.places.provider.PlaceCategory;
import com.ourdate.api.places.provider.PlaceRef;
import com.ourdate.api.places.provider.PoiProvider;
import com.ourdate.api.places.provider.ProviderException;
import com.ourdate.api.places.provider.ProviderPlace;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * POIs from the Geoapify Places API (OpenStreetMap data behind a hosted, cached API). Results keep
 * their OSM identity ({@code N123}, provider {@code osm}), so places stored from Overpass or Photon
 * stay valid and {@link OverpassPoiProvider} can still look up their details. Features without an
 * OSM id are skipped.
 *
 * <p>
 * The API key travels in the query string, so it can show up in client exception messages: errors
 * are rethrown without their cause and with a message that never contains the URL.
 */
public class GeoapifyPoiProvider implements PoiProvider {

	/** The most places Geoapify returns per request. */
	static final int MAX_PAGE_SIZE = 500;

	/** Geoapify category keys per category. A parent key includes its children. */
	static final Map<PlaceCategory, String> CATEGORY_KEYS = new EnumMap<>(Map.of(PlaceCategory.RESTAURANT,
			"catering.restaurant", PlaceCategory.BAR, "catering.bar,catering.pub,catering.biergarten",
			PlaceCategory.CLUB, "adult.nightclub", PlaceCategory.CAFE, "catering.cafe", PlaceCategory.PARK,
			"leisure.park", PlaceCategory.THEATER, "entertainment.culture.theatre", PlaceCategory.CINEMA,
			"entertainment.cinema", PlaceCategory.MUSEUM, "entertainment.museum,entertainment.culture.gallery"));

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Response(List<Feature> features) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Feature(Properties properties) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Properties(String name, Double lat, Double lon, String street, String housenumber, String suburb,
			String city, Datasource datasource) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Datasource(Raw raw) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Raw(@JsonProperty("osm_id") Long osmId, @JsonProperty("osm_type") String osmType) {
	}

	private final RestClient rest;

	private final String apiKey;

	private final int pageSize;

	public GeoapifyPoiProvider(GeoapifyProperties geoapify, OsmProperties osm) {
		this(geoapify, osm, OsmHttp.builder(osm), MAX_PAGE_SIZE);
	}

	GeoapifyPoiProvider(GeoapifyProperties geoapify, OsmProperties osm, RestClient.Builder builder, int pageSize) {
		this.rest = OsmHttp.identify(builder, osm).baseUrl(geoapify.url()).build();
		this.apiKey = geoapify.apiKey();
		this.pageSize = Math.min(pageSize, MAX_PAGE_SIZE);
	}

	@Override
	public List<ProviderPlace> findPois(BoundingBox box, PlaceCategory category, int limit) {
		String categories = CATEGORY_KEYS.get(category);
		if (categories == null) {
			throw new IllegalArgumentException("No Geoapify categories for " + category);
		}
		String rect = String.format(Locale.ROOT, "rect:%.6f,%.6f,%.6f,%.6f", box.west(), box.south(), box.east(),
				box.north());
		List<ProviderPlace> places = new ArrayList<>();
		for (int offset = 0; offset < limit; offset += this.pageSize) {
			int size = Math.min(this.pageSize, limit - offset);
			List<Feature> page = page(categories, rect, size, offset);
			page.stream().map(f -> toPlace(f, category)).filter(Objects::nonNull).forEach(places::add);
			if (page.size() < size) {
				break;
			}
		}
		return places;
	}

	private List<Feature> page(String categories, String rect, int limit, int offset) {
		Response response;
		try {
			response = this.rest.get()
				.uri(uri -> uri.queryParam("categories", "{categories}")
					.queryParam("filter", "{filter}")
					.queryParam("limit", limit)
					.queryParam("offset", offset)
					.queryParam("apiKey", "{apiKey}")
					.build(Map.of("categories", categories, "filter", rect, "apiKey", this.apiKey)))
				.retrieve()
				.body(Response.class);
		}
		catch (RestClientException ex) {
			// No cause and no URL: both would carry the API key.
			throw new ProviderException("Geoapify query failed (" + describe(ex) + ")");
		}
		return response == null || response.features() == null ? List.of() : response.features();
	}

	/**
	 * Why a call failed: the HTTP status, or the class of the underlying network error (e.g.
	 * {@code HttpTimeoutException}). Never a message: those can quote the URL, which holds the key.
	 */
	static String describe(RestClientException ex) {
		if (ex instanceof RestClientResponseException http) {
			return "HTTP " + http.getStatusCode().value();
		}
		Throwable root = ex;
		while (root.getCause() != null && root.getCause() != root) {
			root = root.getCause();
		}
		return root.getClass().getSimpleName();
	}

	private static ProviderPlace toPlace(Feature feature, PlaceCategory category) {
		Properties p = feature.properties();
		if (p == null || !StringUtils.hasText(p.name()) || p.lat() == null || p.lon() == null
				|| p.datasource() == null || p.datasource().raw() == null
				|| p.datasource().raw().osmId() == null || p.datasource().raw().osmType() == null) {
			return null;
		}
		try {
			Raw raw = p.datasource().raw();
			return new ProviderPlace(new PlaceRef(OsmTags.PROVIDER, OsmTags.providerId(raw.osmType(), raw.osmId())),
					p.name(), new LatLon(p.lat(), p.lon()), category,
					OsmTags.address(p.street(), p.housenumber(), p.suburb(), p.city()));
		}
		catch (IllegalArgumentException ex) {
			return null;
		}
	}

}
