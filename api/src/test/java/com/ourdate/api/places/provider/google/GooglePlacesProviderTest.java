package com.ourdate.api.places.provider.google;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.ExpectedCount.never;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.List;
import java.util.Optional;

import com.ourdate.api.places.provider.BoundingBox;
import com.ourdate.api.places.provider.LatLon;
import com.ourdate.api.places.provider.PlaceCategory;
import com.ourdate.api.places.provider.PlaceDetails;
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

/** The Google Places provider against canned responses (no network, no real key). */
class GooglePlacesProviderTest {

	static final String KEY = "secret-test-key";

	static final GooglePlacesProperties PROPERTIES = new GooglePlacesProperties(KEY, "https://google.test/v1", null);

	static final BoundingBox BOX = new BoundingBox(-23.6, -46.68, -23.54, -46.64);

	RestClient.Builder builder = RestClient.builder();

	MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

	GooglePlacesProvider provider = new GooglePlacesProvider(PROPERTIES, builder);

	static String place(String id, String name, double lat, double lon) {
		return """
				{"id":"%s","displayName":{"text":"%s","languageCode":"pt"},
				 "location":{"latitude":%s,"longitude":%s},
				 "formattedAddress":"R. Augusta, 100 - Consolação, São Paulo - SP"}
				""".formatted(id, name, lat, lon);
	}

	@Test
	void searchesTheCircleAroundTheBoxWithTheKeyInAHeader() {
		server.expect(requestTo("https://google.test/v1/places:searchNearby"))
			.andExpect(method(HttpMethod.POST))
			.andExpect(header("X-Goog-Api-Key", KEY))
			.andExpect(header("X-Goog-FieldMask", GooglePlacesProvider.SEARCH_FIELDS))
			.andExpect(jsonPath("$.includedTypes", Matchers.contains("cafe", "coffee_shop")))
			.andExpect(jsonPath("$.maxResultCount").value(20))
			.andExpect(jsonPath("$.locationRestriction.circle.center.latitude", Matchers.closeTo(-23.57, 1e-9)))
			.andExpect(jsonPath("$.locationRestriction.circle.center.longitude", Matchers.closeTo(-46.66, 1e-9)))
			.andExpect(jsonPath("$.locationRestriction.circle.radius", Matchers.closeTo(3910, 10)))
			.andRespond(withSuccess("{\"places\":[" + place("ChIJabc", "Café A", -23.57, -46.65) + "]}",
					MediaType.APPLICATION_JSON));

		List<ProviderPlace> pois = provider.findPois(BOX, PlaceCategory.CAFE, 100);

		server.verify();
		assertThat(pois).singleElement().satisfies(p -> {
			assertThat(p.ref()).isEqualTo(new PlaceRef("google", "ChIJabc"));
			assertThat(p.name()).isEqualTo("Café A");
			assertThat(p.category()).isEqualTo(PlaceCategory.CAFE);
			assertThat(p.location()).isEqualTo(new LatLon(-23.57, -46.65));
			assertThat(p.address()).isEqualTo("R. Augusta, 100 - Consolação, São Paulo - SP");
		});
	}

	@Test
	void dropsPlacesOutsideTheBoxOrWithoutAName() {
		server.expect(requestTo("https://google.test/v1/places:searchNearby"))
			.andRespond(withSuccess("{\"places\":[" + place("in", "Inside", -23.57, -46.65) + ","
					+ place("out", "Corner of the circle", -23.535, -46.635) + ","
					+ "{\"id\":\"noname\",\"location\":{\"latitude\":-23.57,\"longitude\":-46.65}}]}",
					MediaType.APPLICATION_JSON));

		assertThat(provider.findPois(BOX, PlaceCategory.CAFE, 100)).extracting(ProviderPlace::name)
			.containsExactly("Inside");
	}

	@Test
	void anEmptyAnswerHasNoPlaces() {
		server.expect(requestTo("https://google.test/v1/places:searchNearby"))
			.andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

		assertThat(provider.findPois(BOX, PlaceCategory.PARK, 10)).isEmpty();
	}

	@Test
	void failuresNeverMentionTheKey() {
		server.expect(requestTo("https://google.test/v1/places:searchNearby"))
			.andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).body("{\"error\":{\"status\":\"RESOURCE_EXHAUSTED\"}}"));

		assertThatThrownBy(() -> provider.findPois(BOX, PlaceCategory.BAR, 10)).isInstanceOf(ProviderException.class)
			.hasMessageContaining("HTTP 429")
			.hasMessageNotContaining(KEY)
			.hasNoCause();
	}

	@Test
	void looksUpDetailsOfItsOwnPlaces() {
		server.expect(requestTo("https://google.test/v1/places/ChIJabc"))
			.andExpect(method(HttpMethod.GET))
			.andExpect(header("X-Goog-Api-Key", KEY))
			.andExpect(header("X-Goog-FieldMask", GooglePlacesProvider.DETAILS_FIELDS))
			.andRespond(withSuccess("""
					{"id":"ChIJabc","displayName":{"text":"Bar B"},"location":{"latitude":-23.57,"longitude":-46.65},
					 "formattedAddress":"R. Augusta, 100","types":["pub","bar","point_of_interest"],
					 "websiteUri":"https://bar.example","nationalPhoneNumber":"(11) 1234-5678",
					 "regularOpeningHours":{"weekdayDescriptions":["Monday: Closed","Tuesday: 6:00 PM – 1:00 AM"]}}
					""", MediaType.APPLICATION_JSON));

		Optional<PlaceDetails> details = provider.details(new PlaceRef("google", "ChIJabc"));

		server.verify();
		assertThat(details).hasValueSatisfying(d -> {
			assertThat(d.place().name()).isEqualTo("Bar B");
			assertThat(d.place().category()).isEqualTo(PlaceCategory.BAR);
			assertThat(d.website()).isEqualTo("https://bar.example");
			assertThat(d.phone()).isEqualTo("(11) 1234-5678");
			assertThat(d.openingHours()).isEqualTo("Monday: Closed; Tuesday: 6:00 PM – 1:00 AM");
		});
	}

	@Test
	void unknownPlacesHaveNoDetails() {
		server.expect(requestTo("https://google.test/v1/places/ChIJgone"))
			.andRespond(withStatus(HttpStatus.NOT_FOUND));

		assertThat(provider.details(new PlaceRef("google", "ChIJgone"))).isEmpty();
	}

	@Test
	void otherProvidersRefsAreNotLookedUp() {
		server.expect(never(), requestTo(Matchers.anything()));

		assertThat(provider.details(new PlaceRef("osm", "N123"))).isEmpty();
		assertThat(provider.details(new PlaceRef("google", "../places:searchNearby"))).isEmpty();
		server.verify();
	}

	@Test
	void detailsFailuresAreProviderExceptions() {
		server.expect(requestTo("https://google.test/v1/places/ChIJabc"))
			.andRespond(withStatus(HttpStatus.FORBIDDEN));

		assertThatThrownBy(() -> provider.details(new PlaceRef("google", "ChIJabc")))
			.isInstanceOf(ProviderException.class)
			.hasMessageContaining("HTTP 403");
	}

	@Test
	void unmatchedTypesAreOther() {
		assertThat(GooglePlacesProvider.categoryOf(List.of("gym"))).isEqualTo(PlaceCategory.OTHER);
		assertThat(GooglePlacesProvider.categoryOf(null)).isEqualTo(PlaceCategory.OTHER);
	}

}
