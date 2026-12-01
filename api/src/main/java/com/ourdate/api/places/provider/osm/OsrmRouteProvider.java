package com.ourdate.api.places.provider.osm;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.ourdate.api.places.provider.LatLon;
import com.ourdate.api.places.provider.NoRouteException;
import com.ourdate.api.places.provider.ProviderException;
import com.ourdate.api.places.provider.Route;
import com.ourdate.api.places.provider.RouteProvider;
import com.ourdate.api.places.provider.TravelMode;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Routes from OSRM servers ({@code GET /route/v1/driving/{lon,lat;...}}), one server per mode,
 * because an OSRM instance serves a single profile (the profile segment of the URL is ignored).
 * The defaults are the FOSSGIS servers at routing.openstreetmap.de. OSRM has no public transit, so
 * {@link TravelMode#TRANSIT} is never supported.
 */
public class OsrmRouteProvider implements RouteProvider {

	@JsonIgnoreProperties(ignoreUnknown = true)
	record OsrmResponse(String code, String message, List<OsrmRoute> routes) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record OsrmRoute(double distance, double duration, Geometry geometry) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Geometry(List<List<Double>> coordinates) {
	}

	private final Map<TravelMode, RestClient> servers = new EnumMap<>(TravelMode.class);

	public OsrmRouteProvider(OsmProperties properties) {
		this(properties, () -> OsmHttp.builder(properties));
	}

	OsrmRouteProvider(OsmProperties properties, Supplier<RestClient.Builder> builders) {
		add(TravelMode.WALK, properties.osrmWalkUrl(), properties, builders);
		add(TravelMode.DRIVE, properties.osrmDriveUrl(), properties, builders);
	}

	private void add(TravelMode mode, String url, OsmProperties properties, Supplier<RestClient.Builder> builders) {
		if (StringUtils.hasText(url)) {
			this.servers.put(mode, OsmHttp.identify(builders.get(), properties).baseUrl(url).build());
		}
	}

	@Override
	public Set<TravelMode> supportedModes() {
		return this.servers.isEmpty() ? Set.of() : EnumSet.copyOf(this.servers.keySet());
	}

	@Override
	public Route route(List<LatLon> points, TravelMode mode) {
		RestClient rest = this.servers.get(mode);
		if (rest == null) {
			throw new IllegalArgumentException("Unsupported travel mode " + mode);
		}
		if (points.size() < 2) {
			throw new IllegalArgumentException("A route needs at least 2 points");
		}
		String coordinates = points.stream()
			.map(p -> String.format(Locale.ROOT, "%.6f,%.6f", p.lon(), p.lat()))
			.collect(Collectors.joining(";"));
		OsrmResponse response;
		try {
			response = rest.get()
				.uri("/route/v1/driving/" + coordinates + "?overview=full&geometries=geojson")
				// OSRM answers 400 with a JSON code (e.g. NoRoute) for unroutable requests.
				.exchange((request, res) -> res.getStatusCode().is5xxServerError() ? null
						: res.bodyTo(OsrmResponse.class));
		}
		catch (RestClientException ex) {
			throw new ProviderException("OSRM route failed", ex);
		}
		if (response == null) {
			throw new ProviderException("OSRM answered with a server error");
		}
		if ("NoRoute".equals(response.code()) || "NoSegment".equals(response.code())) {
			throw new NoRouteException(response.message());
		}
		if (!"Ok".equals(response.code()) || response.routes() == null || response.routes().isEmpty()) {
			throw new ProviderException("OSRM answered " + response.code() + ": " + response.message());
		}
		OsrmRoute route = response.routes().get(0);
		List<LatLon> path = route.geometry() == null || route.geometry().coordinates() == null ? List.of()
				: route.geometry().coordinates().stream().map(c -> new LatLon(c.get(1), c.get(0))).toList();
		return new Route(mode, route.distance(), route.duration(), path);
	}

}
