package com.ourdate.api.places.provider.google;

import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The Google Places provider. Active only when {@code GOOGLE_PLACES_API_KEY} is set; where it sits
 * in the POI chain is decided by {@link com.ourdate.api.places.provider.ProviderChainConfig}.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnExpression("!'${ourdate.places.google.api-key:}'.isBlank()")
@EnableConfigurationProperties(GooglePlacesProperties.class)
public class GoogleProvidersConfig {

	@Bean
	GooglePlacesProvider googlePlacesProvider(GooglePlacesProperties properties) {
		return new GooglePlacesProvider(properties);
	}

}
