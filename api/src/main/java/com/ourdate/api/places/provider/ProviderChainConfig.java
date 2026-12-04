package com.ourdate.api.places.provider;

import java.util.ArrayList;
import java.util.List;

import com.ourdate.api.places.provider.google.GooglePlacesProvider;
import com.ourdate.api.places.provider.osm.GeoapifyPoiProvider;
import com.ourdate.api.places.provider.osm.OverpassPoiProvider;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

/**
 * The POI and details providers the app uses. POIs: Geoapify, then Google, then Overpass, skipping
 * the optional ones whose API key is not set. Details: each provider looks up its own places
 * (Geoapify places keep their OSM identity, so Overpass looks those up).
 */
@Configuration(proxyBeanMethods = false)
public class ProviderChainConfig {

	@Bean
	@Primary
	PoiProvider poiProvider(ObjectProvider<GeoapifyPoiProvider> geoapify, ObjectProvider<GooglePlacesProvider> google,
			OverpassPoiProvider overpass) {
		List<PoiProvider> chain = new ArrayList<>();
		geoapify.ifAvailable(chain::add);
		google.ifAvailable(chain::add);
		chain.add(overpass);
		return new FallbackPoiProvider(chain);
	}

	@Bean
	@Primary
	PlaceDetailsProvider placeDetailsProvider(ObjectProvider<GooglePlacesProvider> google,
			OverpassPoiProvider overpass) {
		List<PlaceDetailsProvider> providers = new ArrayList<>();
		providers.add(overpass);
		google.ifAvailable(providers::add);
		return new FirstMatchPlaceDetailsProvider(providers);
	}

}
