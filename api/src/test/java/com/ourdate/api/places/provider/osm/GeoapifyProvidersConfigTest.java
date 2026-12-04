package com.ourdate.api.places.provider.osm;

import static org.assertj.core.api.Assertions.assertThat;

import com.ourdate.api.places.provider.FallbackPoiProvider;
import com.ourdate.api.places.provider.PoiProvider;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** Geoapify is wired in only when an API key is configured. */
class GeoapifyProvidersConfigTest {

	ApplicationContextRunner runner = new ApplicationContextRunner()
		.withUserConfiguration(OsmProvidersConfig.class, GeoapifyProvidersConfig.class);

	@Test
	void overpassOnlyWithoutAKey() {
		runner.withPropertyValues("ourdate.places.geoapify.api-key=").run(context -> {
			assertThat(context).doesNotHaveBean(GeoapifyPoiProvider.class);
			assertThat(context.getBean(PoiProvider.class)).isInstanceOf(OverpassPoiProvider.class);
		});
	}

	@Test
	void geoapifyThenOverpassWithAKey() {
		runner.withPropertyValues("ourdate.places.geoapify.api-key=test-key").run(context -> {
			assertThat(context).hasSingleBean(GeoapifyPoiProvider.class);
			assertThat(context.getBean(PoiProvider.class)).isInstanceOf(FallbackPoiProvider.class);
		});
	}

}
