package com.ourdate.api.places.provider.osm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withTooManyRequests;

import java.time.Duration;
import java.util.List;

import com.ourdate.api.places.provider.BoundingBox;
import com.ourdate.api.places.provider.LatLon;
import com.ourdate.api.places.provider.NoRouteException;
import com.ourdate.api.places.provider.PlaceCategory;
import com.ourdate.api.places.provider.PlaceDetails;
import com.ourdate.api.places.provider.PlaceRef;
import com.ourdate.api.places.provider.ProviderException;
import com.ourdate.api.places.provider.ProviderPlace;
import com.ourdate.api.places.provider.Route;
import com.ourdate.api.places.provider.TravelMode;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** The OSM providers against recorded responses (no network). */
class OsmProvidersTest {

	static final String UA = "OurDate/0.1 (+https://github.com/ourdate)";

	static final OsmProperties PROPERTIES = new OsmProperties(null, Duration.ofSeconds(1), "https://photon.test",
			"https://overpass.test/api/interpreter", "https://osrm.test/foot", "https://osrm.test/car");

	static Resource fixture(String name) {
		return new ClassPathResource("fixtures/osm/" + name);
	}

	@Nested
	class Photon {

		RestClient.Builder builder = RestClient.builder();

		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

		PhotonSearchProvider provider = new PhotonSearchProvider(PROPERTIES, builder);

		@Test
		void mapsResultsToOurPlaces() {
			server.expect(requestTo(Matchers.startsWith("https://photon.test/api?")))
				.andExpect(method(HttpMethod.GET))
				.andExpect(header(HttpHeaders.USER_AGENT, UA))
				.andExpect(queryParam("q", "ibirapuera"))
				.andExpect(queryParam("limit", "8"))
				.andExpect(queryParam("lat", "-23.55"))
				.andExpect(queryParam("lon", "-46.63"))
				.andRespond(withSuccess(fixture("photon-search.json"), MediaType.APPLICATION_JSON));

			List<ProviderPlace> results = provider.search("ibirapuera", new LatLon(-23.55, -46.63), 8);

			server.verify();
			assertThat(results).hasSize(3);
			ProviderPlace park = results.get(2);
			assertThat(park.ref()).isEqualTo(new PlaceRef("osm", "W125450993"));
			assertThat(park.name()).isEqualTo("Parque Ibirapuera");
			assertThat(park.category()).isEqualTo(PlaceCategory.PARK);
			assertThat(park.location()).isEqualTo(new LatLon(-23.5877126, -46.6585214));
			assertThat(park.address()).isEqualTo("Avenida Pedro Álvares Cabral, Ibirapuera, São Paulo");
			assertThat(results.get(0).category()).isEqualTo(PlaceCategory.OTHER);
		}

		@Test
		void encodesTheQueryAndOmitsTheBias() {
			server.expect(requestTo(Matchers.containsString("q=caf%C3%A9%20%26%20bar")))
				.andExpect(request -> assertThat(request.getURI().getQuery()).doesNotContain("lat="))
				.andRespond(withSuccess("{\"type\":\"FeatureCollection\",\"features\":[]}", MediaType.APPLICATION_JSON));

			assertThat(provider.search("café & bar", null, 5)).isEmpty();
			server.verify();
		}

		@Test
		void reportsFailures() {
			server.expect(requestTo(Matchers.startsWith("https://photon.test/api"))).andRespond(withServerError());

			assertThatThrownBy(() -> provider.search("x y", null, 5)).isInstanceOf(ProviderException.class);
		}

	}

	@Nested
	class Overpass {

		RestClient.Builder builder = RestClient.builder();

		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

		OverpassPoiProvider provider = new OverpassPoiProvider(PROPERTIES, builder);

		@Test
		void queriesNamedPoisOfTheCategoryInTheBox() {
			server.expect(requestTo("https://overpass.test/api/interpreter"))
				.andExpect(method(HttpMethod.POST))
				.andExpect(header(HttpHeaders.USER_AGENT, UA))
				.andExpect(content().formDataContains(java.util.Map.of("data",
						"[out:json][timeout:25];nwr[\"amenity\"=\"cafe\"][\"name\"](-23.600000,-46.680000,-23.540000,-46.640000);out center tags 100;")))
				.andRespond(withSuccess(fixture("overpass-cafes.json"), MediaType.APPLICATION_JSON));

			List<ProviderPlace> pois = provider.findPois(new BoundingBox(-23.6, -46.68, -23.54, -46.64),
					PlaceCategory.CAFE, 100);

			server.verify();
			assertThat(pois).extracting(ProviderPlace::name).containsExactly("Starbucks", "Bacurim", "Café do Parque");
			assertThat(pois.get(0).ref()).isEqualTo(new PlaceRef("osm", "N2576273169"));
			assertThat(pois.get(0).address()).isEqualTo("Avenida Paulista, 1499 L2, São Paulo");
			assertThat(pois.get(1).address()).isNull();
			assertThat(pois.get(2).ref().providerId()).isEqualTo("W125450993");
			assertThat(pois.get(2).location()).isEqualTo(new LatLon(-23.5877126, -46.6585214));
			assertThat(pois).allMatch(p -> p.category() == PlaceCategory.CAFE);
		}

		@Test
		void usesARegexForMultiValueCategories() {
			server.expect(content().formDataContains(java.util.Map.of("data",
					"[out:json][timeout:25];nwr[\"amenity\"~\"^(bar|pub|biergarten)$\"][\"name\"](0.000000,0.000000,0.010000,0.010000);out center tags 10;")))
				.andRespond(withSuccess("{\"elements\":[]}", MediaType.APPLICATION_JSON));

			assertThat(provider.findPois(new BoundingBox(0, 0, 0.01, 0.01), PlaceCategory.BAR, 10)).isEmpty();
			server.verify();
		}

		@Test
		void looksUpDetailsByOsmId() {
			server.expect(content().formDataContains(
					java.util.Map.of("data", "[out:json][timeout:15];way(125450993);out center tags;")))
				.andRespond(withSuccess(fixture("overpass-details.json"), MediaType.APPLICATION_JSON));

			PlaceDetails details = provider.details(new PlaceRef("osm", "W125450993")).orElseThrow();

			assertThat(details.place().name()).isEqualTo("Parque Ibirapuera");
			assertThat(details.place().category()).isEqualTo(PlaceCategory.PARK);
			assertThat(details.website()).isEqualTo("https://parqueibirapuera.org");
			assertThat(details.openingHours()).isEqualTo("Mo-Su 05:00-24:00");
			assertThat(details.phone()).isNull();
		}

		@Test
		void ignoresRefsItCannotResolve() {
			assertThat(provider.details(new PlaceRef("google", "ChIJ123"))).isEmpty();
			assertThat(provider.details(new PlaceRef("osm", "X1"))).isEmpty();
			assertThat(provider.details(new PlaceRef("osm", "N1);out;node(2"))).isEmpty();
			server.verify(); // no request
		}

		@Test
		void fallsBackToTheNextMirrorWhenTheFirstFails() {
			OsmProperties withMirror = new OsmProperties(null, Duration.ofSeconds(1), "https://photon.test",
					"https://overpass.test/api/interpreter", "https://osrm.test/foot", "https://osrm.test/car",
					List.of("https://mirror.test/api/interpreter"));
			RestClient.Builder b = RestClient.builder();
			MockRestServiceServer s = MockRestServiceServer.bindTo(b).build();
			s.expect(requestTo("https://overpass.test/api/interpreter")).andRespond(withStatus(HttpStatus.BAD_GATEWAY));
			s.expect(requestTo("https://mirror.test/api/interpreter"))
				.andRespond(withSuccess(fixture("overpass-cafes.json"), MediaType.APPLICATION_JSON));

			List<ProviderPlace> pois = new OverpassPoiProvider(withMirror, b)
				.findPois(new BoundingBox(-23.6, -46.68, -23.54, -46.64), PlaceCategory.CAFE, 100);

			s.verify();
			assertThat(pois).isNotEmpty();
		}

		@Test
		void failsOnlyWhenEveryMirrorFails() {
			OsmProperties withMirror = new OsmProperties(null, Duration.ofSeconds(1), "https://photon.test",
					"https://overpass.test/api/interpreter", "https://osrm.test/foot", "https://osrm.test/car",
					List.of("https://mirror.test/api/interpreter"));
			RestClient.Builder b = RestClient.builder();
			MockRestServiceServer s = MockRestServiceServer.bindTo(b).build();
			s.expect(requestTo("https://overpass.test/api/interpreter")).andRespond(withTooManyRequests());
			s.expect(requestTo("https://mirror.test/api/interpreter")).andRespond(withServerError());

			assertThatThrownBy(() -> new OverpassPoiProvider(withMirror, b).findPois(new BoundingBox(0, 0, 1, 1),
					PlaceCategory.PARK, 10))
				.isInstanceOf(ProviderException.class);
			s.verify();
		}

		@Test
		void reportsRateLimiting() {
			server.expect(requestTo("https://overpass.test/api/interpreter")).andRespond(withTooManyRequests());

			assertThatThrownBy(() -> provider.findPois(new BoundingBox(0, 0, 1, 1), PlaceCategory.PARK, 10))
				.isInstanceOf(ProviderException.class);
		}

	}

	@Nested
	class Osrm {

		RestClient.Builder walk = RestClient.builder();

		RestClient.Builder drive = RestClient.builder();

		MockRestServiceServer walkServer = MockRestServiceServer.bindTo(walk).build();

		MockRestServiceServer driveServer = MockRestServiceServer.bindTo(drive).build();

		OsrmRouteProvider provider = new OsrmRouteProvider(PROPERTIES,
				new java.util.ArrayDeque<>(List.of(walk, drive))::pop);

		@Test
		void supportsWalkAndDriveButNotTransit() {
			assertThat(provider.supportedModes()).containsExactlyInAnyOrder(TravelMode.WALK, TravelMode.DRIVE);
			OsmProperties walkOnly = new OsmProperties(null, null, null, null, "https://osrm.test/foot", "");
			assertThat(new OsrmRouteProvider(walkOnly).supportedModes()).containsExactly(TravelMode.WALK);
		}

		@Test
		void routesThroughOrderedPointsOnTheModesServer() {
			walkServer
				.expect(requestTo("https://osrm.test/foot/route/v1/driving/"
						+ "-46.657600,-23.587400;-46.652300,-23.561400?overview=full&geometries=geojson"))
				.andExpect(header(HttpHeaders.USER_AGENT, UA))
				.andRespond(withSuccess(fixture("osrm-route.json"), MediaType.APPLICATION_JSON));

			Route route = provider.route(List.of(new LatLon(-23.5874, -46.6576), new LatLon(-23.5614, -46.6523)),
					TravelMode.WALK);

			walkServer.verify();
			assertThat(route.mode()).isEqualTo(TravelMode.WALK);
			assertThat(route.distanceMeters()).isEqualTo(4193.8);
			assertThat(route.durationSeconds()).isEqualTo(3355);
			assertThat(route.path()).hasSize(4).first().isEqualTo(new LatLon(-23.587364, -46.657566));
		}

		@Test
		void reportsNoRoute() {
			driveServer.expect(requestTo(Matchers.startsWith("https://osrm.test/car/route/v1/driving/")))
				.andRespond(withStatus(HttpStatus.BAD_REQUEST).body(fixture("osrm-noroute.json"))
					.contentType(MediaType.APPLICATION_JSON));

			assertThatThrownBy(() -> provider.route(List.of(new LatLon(0, 0), new LatLon(1, 1)), TravelMode.DRIVE))
				.isInstanceOf(NoRouteException.class);
		}

		@Test
		void reportsServerErrors() {
			driveServer.expect(requestTo(Matchers.startsWith("https://osrm.test/car/"))).andRespond(withServerError());

			assertThatThrownBy(() -> provider.route(List.of(new LatLon(0, 0), new LatLon(1, 1)), TravelMode.DRIVE))
				.isInstanceOf(ProviderException.class);
		}

		@Test
		void rejectsUnsupportedModes() {
			assertThatThrownBy(() -> provider.route(List.of(new LatLon(0, 0), new LatLon(1, 1)), TravelMode.TRANSIT))
				.isInstanceOf(IllegalArgumentException.class);
		}

	}

}
