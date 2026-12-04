package com.ourdate.api.places.provider.google;

import java.net.http.HttpClient;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.ourdate.api.places.provider.BoundingBox;
import com.ourdate.api.places.provider.LatLon;
import com.ourdate.api.places.provider.PlaceCategory;
import com.ourdate.api.places.provider.PlaceDetails;
import com.ourdate.api.places.provider.PlaceDetailsProvider;
import com.ourdate.api.places.provider.PlaceRef;
import com.ourdate.api.places.provider.PoiProvider;
import com.ourdate.api.places.provider.ProviderException;
import com.ourdate.api.places.provider.ProviderPlace;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.util.StringUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * POIs and details from the Google Places API (New). Places are identified by their Google place
 * id (provider {@code google}), so details of a place found here are looked up here too.
 *
 * <p>
 * POIs use Nearby Search, which takes a circle and returns at most {@value #MAX_RESULTS} places:
 * the circle around the box is queried and the results outside the box are dropped. The API key
 * travels in a header, and errors are rethrown with only the HTTP status, never the request.
 */
public class GooglePlacesProvider implements PoiProvider, PlaceDetailsProvider {

	public static final String PROVIDER = "google";

	/** The most places Nearby Search returns. */
	static final int MAX_RESULTS = 20;

	/** The largest radius Nearby Search accepts, in meters. */
	static final double MAX_RADIUS = 50_000;

	/** Google place types (Table A) per category. */
	static final Map<PlaceCategory, List<String>> CATEGORY_TYPES = new EnumMap<>(Map.of(PlaceCategory.RESTAURANT,
			List.of("restaurant"), PlaceCategory.BAR, List.of("bar", "pub"), PlaceCategory.CLUB,
			List.of("night_club"), PlaceCategory.CAFE, List.of("cafe", "coffee_shop"), PlaceCategory.PARK,
			List.of("park"), PlaceCategory.THEATER, List.of("performing_arts_theater"), PlaceCategory.CINEMA,
			List.of("movie_theater"), PlaceCategory.MUSEUM, List.of("museum", "art_gallery")));

	static final String SEARCH_FIELDS = "places.id,places.displayName,places.location,places.formattedAddress";

	static final String DETAILS_FIELDS = "id,displayName,location,formattedAddress,types,websiteUri,"
			+ "nationalPhoneNumber,regularOpeningHours.weekdayDescriptions";

	private static final Pattern PLACE_ID = Pattern.compile("[A-Za-z0-9_-]{1,128}");

	private static final double EARTH_RADIUS = 6_371_000;

	record LatLng(double latitude, double longitude) {
	}

	record Circle(LatLng center, double radius) {
	}

	record LocationRestriction(Circle circle) {
	}

	record NearbyRequest(List<String> includedTypes, int maxResultCount, LocationRestriction locationRestriction) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record NearbyResponse(List<Place> places) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record LocalizedText(String text) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record OpeningHours(List<String> weekdayDescriptions) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Place(String id, LocalizedText displayName, LatLng location, String formattedAddress, List<String> types,
			String websiteUri, String nationalPhoneNumber, OpeningHours regularOpeningHours) {
	}

	private final RestClient rest;

	public GooglePlacesProvider(GooglePlacesProperties properties) {
		this(properties, builder(properties));
	}

	GooglePlacesProvider(GooglePlacesProperties properties, RestClient.Builder builder) {
		this.rest = builder.baseUrl(properties.url()).defaultHeader("X-Goog-Api-Key", properties.apiKey()).build();
	}

	private static RestClient.Builder builder(GooglePlacesProperties properties) {
		JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
				HttpClient.newBuilder().connectTimeout(properties.timeout()).build());
		factory.setReadTimeout(properties.timeout());
		return RestClient.builder().requestFactory(factory);
	}

	@Override
	public List<ProviderPlace> findPois(BoundingBox box, PlaceCategory category, int limit) {
		List<String> types = CATEGORY_TYPES.get(category);
		if (types == null) {
			throw new IllegalArgumentException("No Google place types for " + category);
		}
		LatLon center = box.center();
		double radius = Math.max(1, Math.min(MAX_RADIUS, distance(center, new LatLon(box.north(), box.east()))));
		NearbyRequest request = new NearbyRequest(types, Math.max(1, Math.min(limit, MAX_RESULTS)),
				new LocationRestriction(new Circle(new LatLng(center.lat(), center.lon()), radius)));
		NearbyResponse response;
		try {
			response = this.rest.post()
				.uri("/places:searchNearby")
				.header("X-Goog-FieldMask", SEARCH_FIELDS)
				.contentType(MediaType.APPLICATION_JSON)
				.body(request)
				.retrieve()
				.body(NearbyResponse.class);
		}
		catch (RestClientException ex) {
			throw new ProviderException("Google Nearby Search failed (" + describe(ex) + ")");
		}
		if (response == null || response.places() == null) {
			return List.of();
		}
		return response.places()
			.stream()
			.map(p -> toPlace(p, category))
			.filter(Objects::nonNull)
			.filter(p -> box.contains(p.location()))
			.limit(limit)
			.toList();
	}

	@Override
	public Optional<PlaceDetails> details(PlaceRef ref) {
		if (!PROVIDER.equals(ref.provider()) || !PLACE_ID.matcher(ref.providerId()).matches()) {
			return Optional.empty();
		}
		Place place;
		try {
			place = this.rest.get()
				.uri("/places/{id}", ref.providerId())
				.header("X-Goog-FieldMask", DETAILS_FIELDS)
				.retrieve()
				.body(Place.class);
		}
		catch (HttpClientErrorException ex) {
			if (ex.getStatusCode() == HttpStatus.NOT_FOUND) {
				return Optional.empty();
			}
			throw new ProviderException("Google Place Details failed (" + describe(ex) + ")");
		}
		catch (RestClientException ex) {
			throw new ProviderException("Google Place Details failed (" + describe(ex) + ")");
		}
		if (place == null) {
			return Optional.empty();
		}
		ProviderPlace snapshot = toPlace(place, categoryOf(place.types()));
		if (snapshot == null) {
			return Optional.empty();
		}
		String hours = place.regularOpeningHours() == null || place.regularOpeningHours().weekdayDescriptions() == null
				? null : String.join("; ", place.regularOpeningHours().weekdayDescriptions());
		return Optional.of(new PlaceDetails(snapshot, blankToNull(place.websiteUri()),
				blankToNull(place.nationalPhoneNumber()), blankToNull(hours)));
	}

	static PlaceCategory categoryOf(List<String> types) {
		if (types != null) {
			for (String type : types) {
				for (Map.Entry<PlaceCategory, List<String>> entry : CATEGORY_TYPES.entrySet()) {
					if (entry.getValue().contains(type)) {
						return entry.getKey();
					}
				}
			}
		}
		return PlaceCategory.OTHER;
	}

	private static ProviderPlace toPlace(Place p, PlaceCategory category) {
		if (p == null || !StringUtils.hasText(p.id()) || p.displayName() == null
				|| !StringUtils.hasText(p.displayName().text()) || p.location() == null) {
			return null;
		}
		try {
			return new ProviderPlace(new PlaceRef(PROVIDER, p.id()), p.displayName().text(),
					new LatLon(p.location().latitude(), p.location().longitude()), category,
					blankToNull(p.formattedAddress()));
		}
		catch (IllegalArgumentException ex) {
			return null;
		}
	}

	/** Great-circle distance in meters. */
	static double distance(LatLon a, LatLon b) {
		double dLat = Math.toRadians(b.lat() - a.lat());
		double dLon = Math.toRadians(b.lon() - a.lon());
		double h = Math.pow(Math.sin(dLat / 2), 2)
				+ Math.cos(Math.toRadians(a.lat())) * Math.cos(Math.toRadians(b.lat())) * Math.pow(Math.sin(dLon / 2), 2);
		return 2 * EARTH_RADIUS * Math.asin(Math.min(1, Math.sqrt(h)));
	}

	private static String describe(RestClientException ex) {
		return ex instanceof RestClientResponseException http ? "HTTP " + http.getStatusCode().value()
				: ex.getClass().getSimpleName();
	}

	private static String blankToNull(String value) {
		return StringUtils.hasText(value) ? value : null;
	}

}
