package com.ourdate.api.places;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.ourdate.api.config.CorsConfig;
import com.ourdate.api.config.SecurityConfig;
import com.ourdate.api.places.PlaceInfoService.Photo;
import com.ourdate.api.places.PlaceInfoService.PlaceInfo;
import com.ourdate.api.places.PoiService.PoiResult;
import com.ourdate.api.places.provider.PlacePhoto;
import com.ourdate.api.places.provider.BoundingBox;
import com.ourdate.api.places.provider.LatLon;
import com.ourdate.api.places.provider.NoRouteException;
import com.ourdate.api.places.provider.PlaceCategory;
import com.ourdate.api.places.provider.PlaceRef;
import com.ourdate.api.places.provider.PlaceSearchProvider;
import com.ourdate.api.places.provider.ProviderException;
import com.ourdate.api.places.provider.ProviderPlace;
import com.ourdate.api.places.provider.Route;
import com.ourdate.api.places.provider.RouteProvider;
import com.ourdate.api.places.provider.TravelMode;
import com.ourdate.api.user.ActiveUserCheck;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest(controllers = { DiscoveryController.class, RouteController.class })
@Import({ SecurityConfig.class, CorsConfig.class })
class DiscoveryControllerTest {

	static final UUID ANA = UUID.fromString("8f6b2c4e-0d1a-4c55-9a6e-2b1f3c4d5e6f");

	static final ProviderPlace STARBUCKS = new ProviderPlace(new PlaceRef("osm", "N2576273169"), "Starbucks",
			new LatLon(-23.562291, -46.6557866), PlaceCategory.CAFE, "Avenida Paulista, 1499, São Paulo");

	@Autowired
	MockMvc mvc;

	@MockitoBean
	JwtDecoder jwtDecoder;

	@MockitoBean
	ActiveUserCheck activeUserCheck;

	@MockitoBean
	PlaceSearchProvider search;

	@MockitoBean
	PoiService pois;

	@MockitoBean
	PlaceInfoService info;

	@MockitoBean
	RouteProvider routes;

	static RequestPostProcessor ana() {
		return jwt().jwt(j -> j.subject(ANA.toString()));
	}

	@Test
	void requiresAToken() throws Exception {
		mvc.perform(get("/api/places/search").param("q", "cafe")).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/places/pois")).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/routes/modes")).andExpect(status().isUnauthorized());
	}

	@Test
	void searchesWithTheMapCentreAsBias() throws Exception {
		given(search.search("starbucks", new LatLon(-23.55, -46.63), DiscoveryController.SEARCH_LIMIT))
			.willReturn(List.of(STARBUCKS));

		mvc.perform(get("/api/places/search").with(ana())
			.param("q", " starbucks ")
			.param("lat", "-23.55")
			.param("lon", "-46.63"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.results[0].provider").value("osm"))
			.andExpect(jsonPath("$.results[0].providerId").value("N2576273169"))
			.andExpect(jsonPath("$.results[0].name").value("Starbucks"))
			.andExpect(jsonPath("$.results[0].lat").value(-23.562291))
			.andExpect(jsonPath("$.results[0].category").value("CAFE"))
			.andExpect(jsonPath("$.results[0].address").value("Avenida Paulista, 1499, São Paulo"));
	}

	@Test
	void searchWithoutBias() throws Exception {
		given(search.search(eq("bar do zé"), isNull(), anyInt())).willReturn(List.of());

		mvc.perform(get("/api/places/search").with(ana()).param("q", "bar do zé"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.results").isEmpty());
	}

	@Test
	void searchRejectsShortQueriesAndReportsProviderFailures() throws Exception {
		mvc.perform(get("/api/places/search").with(ana()).param("q", "a")).andExpect(status().isBadRequest());

		given(search.search(any(), any(), anyInt())).willThrow(new ProviderException("down"));
		mvc.perform(get("/api/places/search").with(ana()).param("q", "abc"))
			.andExpect(status().isServiceUnavailable())
			.andExpect(jsonPath("$.code").value(PlaceErrors.PLACES_UNAVAILABLE));
	}

	@Test
	void listsPoisForTheBox() throws Exception {
		given(pois.findPois(new BoundingBox(-23.6, -46.7, -23.5, -46.6), PlaceCategory.CAFE, false))
			.willReturn(new PoiResult(List.of(STARBUCKS), false));

		mvc.perform(get("/api/places/pois").with(ana())
			.param("south", "-23.6")
			.param("west", "-46.7")
			.param("north", "-23.5")
			.param("east", "-46.6")
			.param("category", "CAFE"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.pois[0].name").value("Starbucks"))
			.andExpect(jsonPath("$.truncated").value(false));
	}

	@Test
	void asksForGooglePlacesOnlyForTheGoogleMap() throws Exception {
		given(pois.findPois(any(), eq(PlaceCategory.CAFE), eq(true))).willReturn(new PoiResult(List.of(STARBUCKS), false));

		mvc.perform(get("/api/places/pois").with(ana())
			.param("south", "-23.6")
			.param("west", "-46.7")
			.param("north", "-23.5")
			.param("east", "-46.6")
			.param("category", "CAFE")
			.param("basemap", "GOOGLE"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.pois[0].name").value("Starbucks"));
	}

	@Test
	void returnsLivePlaceInfo() throws Exception {
		given(info.find(new PlaceRef("google", "ChIJabc"))).willReturn(new PlaceInfo("google", 4.6, 1234,
				"https://bar.example", null, "Monday: Closed",
				new Photo("https://lh3.googleusercontent.com/p/x", List.of(new PlacePhoto.Author("Ana", null)))));

		mvc.perform(get("/api/places/info").with(ana()).param("provider", "google").param("providerId", "ChIJabc"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.provider").value("google"))
			.andExpect(jsonPath("$.rating").value(4.6))
			.andExpect(jsonPath("$.ratingCount").value(1234))
			.andExpect(jsonPath("$.photo.url").value("https://lh3.googleusercontent.com/p/x"))
			.andExpect(jsonPath("$.photo.authors[0].displayName").value("Ana"));
	}

	@Test
	void placeInfoErrorsAndValidation() throws Exception {
		mvc.perform(get("/api/places/info").param("provider", "google").param("providerId", "x"))
			.andExpect(status().isUnauthorized());
		given(info.find(any())).willThrow(PlaceErrors.placeNotFound());
		mvc.perform(get("/api/places/info").with(ana()).param("provider", "google").param("providerId", "gone"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value(PlaceErrors.PLACE_NOT_FOUND));
		mvc.perform(get("/api/places/info").with(ana()).param("provider", "google").param("providerId", "../x"))
			.andExpect(status().isBadRequest());
	}

	@Test
	void rejectsInvertedBoxes() throws Exception {
		mvc.perform(get("/api/places/pois").with(ana())
			.param("south", "-23.5")
			.param("west", "-46.7")
			.param("north", "-23.6")
			.param("east", "-46.6")
			.param("category", "CAFE"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value(PlaceErrors.INVALID_AREA));
		verify(pois, never()).findPois(any(), any(), anyBoolean());
	}

	@Test
	void passesServiceErrorsThrough() throws Exception {
		given(pois.findPois(any(), any(), anyBoolean())).willThrow(PlaceErrors.areaTooLarge());

		mvc.perform(get("/api/places/pois").with(ana())
			.param("south", "-24")
			.param("west", "-47")
			.param("north", "-23")
			.param("east", "-46")
			.param("category", "BAR"))
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.code").value(PlaceErrors.AREA_TOO_LARGE));
	}

	@Test
	void listsRouteModes() throws Exception {
		given(routes.supportedModes()).willReturn(Set.of(TravelMode.DRIVE, TravelMode.WALK));

		mvc.perform(get("/api/routes/modes").with(ana()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.modes[0]").value("WALK"))
			.andExpect(jsonPath("$.modes[1]").value("DRIVE"));
	}

	static final String ROUTE_BODY = """
			{"mode":"%s","points":[{"lat":-23.5874,"lon":-46.6576},{"lat":-23.5614,"lon":-46.6523}]}""";

	@Test
	void routesThroughThePoints() throws Exception {
		given(routes.supportedModes()).willReturn(Set.of(TravelMode.WALK));
		given(routes.route(List.of(new LatLon(-23.5874, -46.6576), new LatLon(-23.5614, -46.6523)), TravelMode.WALK))
			.willReturn(new Route(TravelMode.WALK, 4193.8, 3355,
					List.of(new LatLon(-23.5874, -46.6576), new LatLon(-23.5614, -46.6523))));

		mvc.perform(post("/api/routes").with(ana())
			.contentType(MediaType.APPLICATION_JSON)
			.content(ROUTE_BODY.formatted("WALK")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.mode").value("WALK"))
			.andExpect(jsonPath("$.distanceMeters").value(4193.8))
			.andExpect(jsonPath("$.durationSeconds").value(3355.0))
			.andExpect(jsonPath("$.path[1].lat").value(-23.5614));
	}

	@Test
	void routeErrors() throws Exception {
		given(routes.supportedModes()).willReturn(Set.of(TravelMode.WALK));
		mvc.perform(post("/api/routes").with(ana())
			.contentType(MediaType.APPLICATION_JSON)
			.content(ROUTE_BODY.formatted("TRANSIT")))
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.code").value(PlaceErrors.ROUTE_MODE_UNSUPPORTED));

		given(routes.route(any(), any())).willThrow(new NoRouteException("no"));
		mvc.perform(post("/api/routes").with(ana())
			.contentType(MediaType.APPLICATION_JSON)
			.content(ROUTE_BODY.formatted("WALK")))
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.code").value(PlaceErrors.ROUTE_NOT_FOUND));

		mvc.perform(post("/api/routes").with(ana())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"mode\":\"WALK\",\"points\":[{\"lat\":1,\"lon\":1}]}"))
			.andExpect(status().isBadRequest());
	}

}
