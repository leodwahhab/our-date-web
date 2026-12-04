package com.ourdate.api.places.provider.osm;

import java.util.List;

import com.ourdate.api.places.provider.FallbackPoiProvider;
import com.ourdate.api.places.provider.PoiProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

/**
 * Geoapify as the first source of POIs, with Overpass as the fallback. Active only when
 * {@code GEOAPIFY_API_KEY} is set; otherwise POIs come from Overpass alone.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnExpression("!'${ourdate.places.geoapify.api-key:}'.isBlank()")
@EnableConfigurationProperties(GeoapifyProperties.class)
public class GeoapifyProvidersConfig {

	@Bean
	GeoapifyPoiProvider geoapifyPoiProvider(GeoapifyProperties geoapify, OsmProperties osm) {
		return new GeoapifyPoiProvider(geoapify, osm);
	}

	@Bean
	@Primary
	PoiProvider geoapifyThenOverpass(GeoapifyPoiProvider geoapify, OverpassPoiProvider overpass) {
		return new FallbackPoiProvider(List.of(geoapify, overpass));
	}

}
