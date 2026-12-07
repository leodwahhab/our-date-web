package com.ourdate.api.places.provider.osm;

import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The Geoapify POI provider. Active only when {@code GEOAPIFY_API_KEY} is set; where it sits in the
 * POI chain is decided by {@link com.ourdate.api.places.provider.ProviderChainConfig}.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnExpression("!'${ourdate.places.geoapify.api-key:}'.isBlank()")
@EnableConfigurationProperties(GeoapifyProperties.class)
public class GeoapifyProvidersConfig {

	@Bean
	GeoapifyPoiProvider geoapifyPoiProvider(GeoapifyProperties geoapify, OsmProperties osm) {
		return new GeoapifyPoiProvider(geoapify, osm);
	}

}
