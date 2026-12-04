package com.ourdate.api.places.provider.osm;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * POIs and place details from the Overpass API ({@code POST interpreter} with an Overpass QL
 * query). Only named objects; ways and relations are reduced to their centre.
 */
public class OverpassPoiProvider implements PoiProvider, PlaceDetailsProvider {

	private static final Pattern OSM_ID = Pattern.compile("([NWR])(\\d{1,19})");

	@JsonIgnoreProperties(ignoreUnknown = true)
	record OverpassResponse(List<Element> elements) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Element(String type, long id, Double lat, Double lon, Center center, Map<String, String> tags) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Center(double lat, double lon) {
	}

	private static final Logger log = LoggerFactory.getLogger(OverpassPoiProvider.class);

	private final RestClient rest;

	/** The primary endpoint first, then the mirrors. */
	private final List<String> endpoints;

	public OverpassPoiProvider(OsmProperties properties) {
		this(properties, OsmHttp.builder(properties));
	}

	OverpassPoiProvider(OsmProperties properties, RestClient.Builder builder) {
		this.rest = OsmHttp.identify(builder, properties).build();
		this.endpoints = Stream.concat(Stream.of(properties.overpassUrl()), properties.overpassMirrors().stream())
			.distinct()
			.toList();
	}

	@Override
	public List<ProviderPlace> findPois(BoundingBox box, PlaceCategory category, int limit) {
		String bbox = String.format(Locale.ROOT, "%.6f,%.6f,%.6f,%.6f", box.south(), box.west(), box.north(),
				box.east());
		String query = "[out:json][timeout:25];nwr" + OsmTags.overpassFilter(category) + "[\"name\"](" + bbox
				+ ");out center tags " + limit + ";";
		return run(query).stream().map(OverpassPoiProvider::toPlace).filter(Objects::nonNull).toList();
	}

	@Override
	public Optional<PlaceDetails> details(PlaceRef ref) {
		if (!OsmTags.PROVIDER.equals(ref.provider())) {
			return Optional.empty();
		}
		Matcher m = OSM_ID.matcher(ref.providerId());
		if (!m.matches()) {
			return Optional.empty();
		}
		String type = switch (m.group(1)) {
			case "N" -> "node";
			case "W" -> "way";
			default -> "relation";
		};
		String query = "[out:json][timeout:15];" + type + "(" + m.group(2) + ");out center tags;";
		return run(query).stream().map(OverpassPoiProvider::toDetails).filter(Objects::nonNull).findFirst();
	}

	/** Runs the query on each endpoint in turn; the first that answers wins. */
	private List<Element> run(String query) {
		MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
		form.add("data", query);
		RestClientException last = null;
		for (String endpoint : this.endpoints) {
			try {
				OverpassResponse response = this.rest.post()
					.uri(endpoint)
					.contentType(MediaType.APPLICATION_FORM_URLENCODED)
					.body(form)
					.retrieve()
					.body(OverpassResponse.class);
				return response == null || response.elements() == null ? List.of() : response.elements();
			}
			catch (RestClientException ex) {
				log.warn("Overpass endpoint {} failed: {}", endpoint, ex.getMessage());
				last = ex;
			}
		}
		throw new ProviderException("Overpass query failed", last);
	}

	private static ProviderPlace toPlace(Element e) {
		Map<String, String> tags = e.tags() == null ? Map.of() : e.tags();
		String name = tags.get("name");
		Double lat = e.lat() != null ? e.lat() : (e.center() != null ? e.center().lat() : null);
		Double lon = e.lon() != null ? e.lon() : (e.center() != null ? e.center().lon() : null);
		if (!StringUtils.hasText(name) || lat == null || lon == null || e.type() == null) {
			return null;
		}
		try {
			return new ProviderPlace(new PlaceRef(OsmTags.PROVIDER, OsmTags.providerId(e.type(), e.id())), name,
					new LatLon(lat, lon), OsmTags.category(tags), OsmTags.address(tags));
		}
		catch (IllegalArgumentException ex) {
			return null;
		}
	}

	private static PlaceDetails toDetails(Element e) {
		ProviderPlace place = toPlace(e);
		if (place == null) {
			return null;
		}
		Map<String, String> tags = e.tags();
		return new PlaceDetails(place, first(tags, "website", "contact:website"),
				first(tags, "phone", "contact:phone"), tags.get("opening_hours"));
	}

	private static String first(Map<String, String> tags, String... keys) {
		for (String key : keys) {
			if (StringUtils.hasText(tags.get(key))) {
				return tags.get(key);
			}
		}
		return null;
	}

}
