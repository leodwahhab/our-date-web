package com.ourdate.api.places.provider;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.ourdate.api.places.provider.ProviderChainConfig.PlacePhotos;
import com.ourdate.api.places.provider.google.GooglePlacesProvider;
import com.ourdate.api.places.provider.google.GoogleProvidersConfig;
import com.ourdate.api.places.provider.osm.GeoapifyPoiProvider;
import com.ourdate.api.places.provider.osm.GeoapifyProvidersConfig;
import com.ourdate.api.places.provider.osm.OsmProvidersConfig;
import com.ourdate.api.places.provider.osm.OverpassPoiProvider;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.test.util.ReflectionTestUtils;

/** The optional providers join the chains only when their API key is configured. */
class ProviderChainConfigTest {

	ApplicationContextRunner runner = new ApplicationContextRunner().withUserConfiguration(OsmProvidersConfig.class,
			GeoapifyProvidersConfig.class, GoogleProvidersConfig.class, ProviderChainConfig.class);

	@SuppressWarnings("unchecked")
	static List<Class<?>> chain(Object provider) {
		return ((List<Object>) ReflectionTestUtils.getField(provider, "providers")).stream()
			.<Class<?>>map(Object::getClass)
			.toList();
	}

	@Test
	void overpassOnlyWithoutKeys() {
		runner.withPropertyValues("ourdate.places.geoapify.api-key=", "ourdate.places.google.api-key=")
			.run(context -> {
				assertThat(context).doesNotHaveBean(GeoapifyPoiProvider.class)
					.doesNotHaveBean(GooglePlacesProvider.class);
				PoiSources sources = context.getBean(PoiSources.class);
				assertThat(chain(sources.osmMap())).containsExactly(OverpassPoiProvider.class);
				assertThat(sources.googleMap()).isNull();
				assertThat(sources.forBasemap(true)).isSameAs(sources.osmMap());
				assertThat(chain(context.getBean(PlaceDetailsProvider.class)))
					.containsExactly(OverpassPoiProvider.class);
				assertThat(context.getBean(PlacePhotos.class).provider()).isEmpty();
			});
	}

	@Test
	void googleOnlyOnTheGoogleMapWithBothKeys() {
		runner.withPropertyValues("ourdate.places.geoapify.api-key=g", "ourdate.places.google.api-key=k")
			.run(context -> {
				PoiSources sources = context.getBean(PoiSources.class);
				assertThat(chain(sources.osmMap())).containsExactly(GeoapifyPoiProvider.class,
						OverpassPoiProvider.class);
				assertThat(chain(sources.googleMap())).containsExactly(GooglePlacesProvider.class,
						GeoapifyPoiProvider.class, OverpassPoiProvider.class);
				assertThat(chain(context.getBean(PoiProvider.class))).containsExactly(GeoapifyPoiProvider.class,
						OverpassPoiProvider.class);
				assertThat(chain(context.getBean(PlaceDetailsProvider.class)))
					.containsExactly(OverpassPoiProvider.class, GooglePlacesProvider.class);
				assertThat(context.getBean(PlacePhotos.class).provider()).containsInstanceOf(GooglePlacesProvider.class);
			});
	}

	@Test
	void googleThenOverpassOnTheGoogleMapWithOnlyTheGoogleKey() {
		runner.withPropertyValues("ourdate.places.google.api-key=k").run(context -> {
			PoiSources sources = context.getBean(PoiSources.class);
			assertThat(chain(sources.osmMap())).containsExactly(OverpassPoiProvider.class);
			assertThat(chain(sources.googleMap())).containsExactly(GooglePlacesProvider.class,
					OverpassPoiProvider.class);
		});
	}

	@Test
	void geoapifyThenOverpassWithOnlyTheGeoapifyKey() {
		runner.withPropertyValues("ourdate.places.geoapify.api-key=g").run(context -> {
			PoiSources sources = context.getBean(PoiSources.class);
			assertThat(chain(sources.osmMap())).containsExactly(GeoapifyPoiProvider.class, OverpassPoiProvider.class);
			assertThat(sources.googleMap()).isNull();
		});
	}

}
