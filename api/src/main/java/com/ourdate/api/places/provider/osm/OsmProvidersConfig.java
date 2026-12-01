package com.ourdate.api.places.provider.osm;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The OSM provider beans. To use another provider, replace this configuration with one that
 * declares beans for the {@code com.ourdate.api.places.provider} interfaces; nothing else changes.
 * Creating the beans makes no network call.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(OsmProperties.class)
public class OsmProvidersConfig {

	@Bean
	PhotonSearchProvider photonSearchProvider(OsmProperties properties) {
		return new PhotonSearchProvider(properties);
	}

	@Bean
	OverpassPoiProvider overpassPoiProvider(OsmProperties properties) {
		return new OverpassPoiProvider(properties);
	}

	@Bean
	OsrmRouteProvider osrmRouteProvider(OsmProperties properties) {
		return new OsrmRouteProvider(properties);
	}

}
