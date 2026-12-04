package com.ourdate.api.places.provider.osm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.Duration;
import java.util.List;

import com.ourdate.api.places.provider.BoundingBox;
import com.ourdate.api.places.provider.PlaceCategory;
import com.ourdate.api.places.provider.PlaceRef;
import com.ourdate.api.places.provider.ProviderException;
import com.ourdate.api.places.provider.ProviderPlace;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** The Geoapify POI provider against canned responses (no network, no real key). */
class GeoapifyPoiProviderTest {

	static final String KEY = "secret-test-key";

	static final GeoapifyProperties GEOAPIFY = new GeoapifyProperties(KEY, "https://geoapify.test/v2/places");

	static final OsmProperties OSM = new OsmProperties(null, Duration.ofSeconds(1), null, null, null, null);

	static final BoundingBox BOX = new BoundingBox(-23.6, -46.68, -23.54, -46.64);

	RestClient.Builder builder = RestClient.builder();

	MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

	static String feature(String name, String osmType, long osmId) {
		return """
				{"type":"Feature","geometry":{"type":"Point","coordinates":[-46.65,-23.57]},
				 "properties":{"name":"%s","lat":-23.57,"lon":-46.65,"street":"Rua Augusta","housenumber":"100",
				 "suburb":"Consolação","city":"São Paulo","categories":["catering.cafe"],"place_id":"abc",
				 "datasource":{"sourcename":"openstreetmap","raw":{"osm_id":%d,"osm_type":"%s","name":"%s"}}}}
				""".formatted(name, osmId, osmType, name);
	}

	static String collection(String... features) {
		return "{\"type\":\"FeatureCollection\",\"features\":[" + String.join(",", features) + "]}";
	}

	@Test
	void queriesTheCategoryInTheBoxAndKeepsTheOsmIdentity() {
		GeoapifyPoiProvider provider = new GeoapifyPoiProvider(GEOAPIFY, OSM, builder, 500);
		server.expect(requestTo(Matchers.startsWith("https://geoapify.test/v2/places")))
			.andExpect(method(HttpMethod.GET))
			.andExpect(queryParam("categories", "catering.cafe"))
			.andExpect(queryParam("filter", "rect%3A-46.680000%2C-23.600000%2C-46.640000%2C-23.540000"))
			.andExpect(queryParam("limit", "100"))
			.andExpect(queryParam("apiKey", KEY))
			.andRespond(withSuccess(collection(feature("Café A", "n", 11), feature("Café B", "way", 22)),
					MediaType.APPLICATION_JSON));

		List<ProviderPlace> pois = provider.findPois(BOX, PlaceCategory.CAFE, 100);

		server.verify();
		assertThat(pois).extracting(ProviderPlace::ref)
			.containsExactly(new PlaceRef("osm", "N11"), new PlaceRef("osm", "W22"));
		assertThat(pois.get(0).name()).isEqualTo("Café A");
		assertThat(pois.get(0).category()).isEqualTo(PlaceCategory.CAFE);
		assertThat(pois.get(0).location().lat()).isEqualTo(-23.57);
		assertThat(pois.get(0).address()).isEqualTo("Rua Augusta, 100, Consolação, São Paulo");
	}

	@Test
	void skipsFeaturesWithoutANameOrAnOsmId() {
		GeoapifyPoiProvider provider = new GeoapifyPoiProvider(GEOAPIFY, OSM, builder, 500);
		String noOsm = "{\"properties\":{\"name\":\"Other source\",\"lat\":1,\"lon\":2,\"datasource\":{\"raw\":{}}}}";
		String noName = "{\"properties\":{\"lat\":1,\"lon\":2,\"datasource\":{\"raw\":{\"osm_id\":5,\"osm_type\":\"n\"}}}}";
		server.expect(requestTo(Matchers.startsWith("https://geoapify.test/v2/places")))
			.andRespond(withSuccess(collection(noOsm, noName, feature("Ok", "r", 7)), MediaType.APPLICATION_JSON));

		List<ProviderPlace> pois = provider.findPois(BOX, PlaceCategory.PARK, 100);

		assertThat(pois).extracting(p -> p.ref().providerId()).containsExactly("R7");
	}

	@Test
	void pagesUntilAShortPage() {
		GeoapifyPoiProvider provider = new GeoapifyPoiProvider(GEOAPIFY, OSM, builder, 2);
		server.expect(requestTo(Matchers.startsWith("https://geoapify.test/v2/places")))
			.andExpect(queryParam("offset", "0"))
			.andExpect(queryParam("limit", "2"))
			.andRespond(withSuccess(collection(feature("A", "n", 1), feature("B", "n", 2)),
					MediaType.APPLICATION_JSON));
		server.expect(requestTo(Matchers.startsWith("https://geoapify.test/v2/places")))
			.andExpect(queryParam("offset", "2"))
			.andExpect(queryParam("limit", "2"))
			.andRespond(withSuccess(collection(feature("C", "n", 3)), MediaType.APPLICATION_JSON));

		List<ProviderPlace> pois = provider.findPois(BOX, PlaceCategory.CAFE, 10);

		server.verify();
		assertThat(pois).hasSize(3);
	}

	@Test
	void neverAsksForMoreThanTheLimit() {
		GeoapifyPoiProvider provider = new GeoapifyPoiProvider(GEOAPIFY, OSM, builder, 2);
		server.expect(requestTo(Matchers.startsWith("https://geoapify.test/v2/places")))
			.andExpect(queryParam("limit", "2"))
			.andRespond(withSuccess(collection(feature("A", "n", 1), feature("B", "n", 2)),
					MediaType.APPLICATION_JSON));

		assertThat(provider.findPois(BOX, PlaceCategory.CAFE, 2)).hasSize(2);

		server.verify(); // no second request
	}

	@Test
	void failuresNeverLeakTheApiKey() {
		GeoapifyPoiProvider provider = new GeoapifyPoiProvider(GEOAPIFY, OSM, builder, 500);
		server.expect(requestTo(Matchers.startsWith("https://geoapify.test/v2/places")))
			.andRespond(withStatus(HttpStatus.UNAUTHORIZED));

		assertThatThrownBy(() -> provider.findPois(BOX, PlaceCategory.CAFE, 10))
			.isInstanceOf(ProviderException.class)
			.hasMessageContaining("401")
			.hasMessageNotContaining(KEY)
			.hasNoCause();
	}

	@Test
	void everyPlaceCategoryExceptOtherHasGeoapifyKeys() {
		for (PlaceCategory category : PlaceCategory.values()) {
			if (category != PlaceCategory.OTHER) {
				assertThat(GeoapifyPoiProvider.CATEGORY_KEYS).containsKey(category);
			}
		}
	}

}
