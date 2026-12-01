package com.ourdate.api.places.provider.osm;

import java.util.List;
import java.util.Objects;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.ourdate.api.places.provider.LatLon;
import com.ourdate.api.places.provider.PlaceRef;
import com.ourdate.api.places.provider.PlaceSearchProvider;
import com.ourdate.api.places.provider.ProviderException;
import com.ourdate.api.places.provider.ProviderPlace;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriBuilder;

/** Search via Photon ({@code GET /api?q=...}), which returns OSM objects as GeoJSON. */
public class PhotonSearchProvider implements PlaceSearchProvider {

	@JsonIgnoreProperties(ignoreUnknown = true)
	record PhotonResponse(List<Feature> features) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Feature(Geometry geometry, Properties properties) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Geometry(List<Double> coordinates) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Properties(@JsonProperty("osm_type") String osmType, @JsonProperty("osm_id") Long osmId,
			@JsonProperty("osm_key") String osmKey, @JsonProperty("osm_value") String osmValue, String name,
			String street, String housenumber, String district, String city) {
	}

	private final RestClient rest;

	public PhotonSearchProvider(OsmProperties properties) {
		this(properties, OsmHttp.builder(properties));
	}

	PhotonSearchProvider(OsmProperties properties, RestClient.Builder builder) {
		this.rest = OsmHttp.identify(builder, properties).baseUrl(properties.photonUrl()).build();
	}

	@Override
	public List<ProviderPlace> search(String query, LatLon bias, int limit) {
		PhotonResponse response;
		try {
			response = this.rest.get().uri(uri -> {
				UriBuilder b = uri.path("/api").queryParam("q", "{q}").queryParam("limit", limit);
				if (bias != null) {
					b.queryParam("lat", bias.lat()).queryParam("lon", bias.lon());
				}
				return b.build(query);
			}).retrieve().body(PhotonResponse.class);
		}
		catch (RestClientException ex) {
			throw new ProviderException("Photon search failed", ex);
		}
		if (response == null || response.features() == null) {
			return List.of();
		}
		return response.features().stream().map(PhotonSearchProvider::toPlace).filter(Objects::nonNull).toList();
	}

	private static ProviderPlace toPlace(Feature feature) {
		Properties p = feature.properties();
		if (p == null || !StringUtils.hasText(p.name()) || p.osmType() == null || p.osmId() == null
				|| feature.geometry() == null || feature.geometry().coordinates() == null
				|| feature.geometry().coordinates().size() < 2) {
			return null;
		}
		try {
			List<Double> c = feature.geometry().coordinates();
			return new ProviderPlace(new PlaceRef(OsmTags.PROVIDER, OsmTags.providerId(p.osmType(), p.osmId())),
					p.name(), new LatLon(c.get(1), c.get(0)), OsmTags.category(p.osmKey(), p.osmValue()),
					OsmTags.address(p.street(), p.housenumber(), p.district(), p.city()));
		}
		catch (IllegalArgumentException ex) {
			return null;
		}
	}

}
