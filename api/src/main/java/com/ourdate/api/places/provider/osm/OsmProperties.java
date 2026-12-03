package com.ourdate.api.places.provider.osm;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;
import org.springframework.util.StringUtils;

/**
 * The free OSM-based providers, bound from {@code ourdate.places.osm}. All are public services
 * with fair-use policies: keep requests few (POIs are cached) and identify ourselves.
 *
 * @param userAgent sent with every request. Generic, never personal.
 * @param timeout connect and read timeout
 * @param photonUrl Photon search, e.g. {@code https://photon.komoot.io}
 * @param overpassUrl the Overpass interpreter endpoint, e.g.
 * {@code https://overpass-api.de/api/interpreter}
 * @param osrmWalkUrl an OSRM server with a foot profile, e.g.
 * {@code https://routing.openstreetmap.de/routed-foot}. Blank: no walking routes.
 * @param osrmDriveUrl an OSRM server with a car profile, e.g.
 * {@code https://routing.openstreetmap.de/routed-car}. Blank: no driving routes.
 * @param overpassMirrors further Overpass endpoints, tried in order when {@code overpassUrl}
 * fails (the public servers throttle and time out often). May be empty.
 */
@ConfigurationProperties(prefix = "ourdate.places.osm")
public record OsmProperties(String userAgent, Duration timeout, String photonUrl, String overpassUrl,
		String osrmWalkUrl, String osrmDriveUrl, List<String> overpassMirrors) {

	public static final String DEFAULT_USER_AGENT = "OurDate/0.1 (+https://github.com/ourdate)";

	public OsmProperties(String userAgent, Duration timeout, String photonUrl, String overpassUrl,
			String osrmWalkUrl, String osrmDriveUrl) {
		this(userAgent, timeout, photonUrl, overpassUrl, osrmWalkUrl, osrmDriveUrl, List.of());
	}

	@ConstructorBinding
	public OsmProperties {
		userAgent = StringUtils.hasText(userAgent) ? userAgent : DEFAULT_USER_AGENT;
		timeout = timeout != null ? timeout : Duration.ofSeconds(10);
		photonUrl = StringUtils.hasText(photonUrl) ? photonUrl : "https://photon.komoot.io";
		overpassUrl = StringUtils.hasText(overpassUrl) ? overpassUrl : "https://overpass-api.de/api/interpreter";
		overpassMirrors = overpassMirrors == null ? List.of()
				: overpassMirrors.stream().filter(StringUtils::hasText).map(String::trim).toList();
	}

}
