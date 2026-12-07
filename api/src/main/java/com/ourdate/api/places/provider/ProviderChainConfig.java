package com.ourdate.api.places.provider;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.ourdate.api.places.provider.google.GooglePlacesProvider;
import com.ourdate.api.places.provider.osm.GeoapifyPoiProvider;
import com.ourdate.api.places.provider.osm.OverpassPoiProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

/**
 * The providers the app uses, skipping the optional ones whose API key is not set.
 * <ul>
 * <li>POIs on the OSM map: Geoapify, then Overpass.</li>
 * <li>POIs on the Google map: Google, then Geoapify, then Overpass (OSM data may be shown on a
 * Google map; Google data only on a Google map).</li>
 * <li>Details: each provider looks up its own places (Geoapify places keep their OSM identity, so
 * Overpass looks those up).</li>
 * <li>Photos: Google only.</li>
 * </ul>
 *
 * <p>
 * Logs each chain at startup. Per request, {@link FallbackPoiProvider} and
 * {@link FirstMatchPlaceDetailsProvider} log which provider answered (DEBUG, or INFO for a
 * fallback): set {@code LOGGING_LEVEL_COM_OURDATE_API_PLACES_PROVIDER=DEBUG} to see them all.
 */
@Configuration(proxyBeanMethods = false)
public class ProviderChainConfig {

	private static final Logger log = LoggerFactory.getLogger(ProviderChainConfig.class);

	@Bean
	@Primary
	PoiProvider poiProvider(ObjectProvider<GeoapifyPoiProvider> geoapify, OverpassPoiProvider overpass) {
		List<PoiProvider> chain = new ArrayList<>();
		geoapify.ifAvailable(chain::add);
		chain.add(overpass);
		FallbackPoiProvider provider = new FallbackPoiProvider(chain);
		log.info("POIs on the OSM map: {}", provider);
		return provider;
	}

	@Bean
	PoiSources poiSources(PoiProvider poiProvider, ObjectProvider<GooglePlacesProvider> google,
			ObjectProvider<GeoapifyPoiProvider> geoapify, OverpassPoiProvider overpass) {
		GooglePlacesProvider g = google.getIfAvailable();
		if (g == null) {
			log.info("POIs on the Google map: same as the OSM map (Google Places off: GOOGLE_PLACES_API_KEY not set)");
			return new PoiSources(poiProvider, null);
		}
		List<PoiProvider> chain = new ArrayList<>();
		chain.add(g);
		geoapify.ifAvailable(chain::add);
		chain.add(overpass);
		FallbackPoiProvider googleMap = new FallbackPoiProvider(chain);
		log.info("POIs on the Google map: {}", googleMap);
		return new PoiSources(poiProvider, googleMap);
	}

	@Bean
	@Primary
	PlaceDetailsProvider placeDetailsProvider(ObjectProvider<GooglePlacesProvider> google,
			OverpassPoiProvider overpass) {
		List<PlaceDetailsProvider> providers = new ArrayList<>();
		providers.add(overpass);
		google.ifAvailable(providers::add);
		FirstMatchPlaceDetailsProvider provider = new FirstMatchPlaceDetailsProvider(providers);
		log.info("Place details: {}", provider);
		return provider;
	}

	/** Empty when no provider serves photos. */
	@Bean
	PlacePhotos placePhotos(ObjectProvider<GooglePlacesProvider> google) {
		GooglePlacesProvider g = google.getIfAvailable();
		log.info("Place photos: {}", g == null ? "off" : FallbackPoiProvider.name(g));
		return new PlacePhotos(Optional.ofNullable(g));
	}

	/** The photo provider, if any. */
	public record PlacePhotos(Optional<PlacePhotoProvider> provider) {
	}

}
