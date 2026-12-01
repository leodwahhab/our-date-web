package com.ourdate.api.places;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;

import com.ourdate.api.config.CorsConfig;
import com.ourdate.api.config.SecurityConfig;
import com.ourdate.api.places.PlaceRepository.Flags;
import com.ourdate.api.places.PlaceRepository.Place;
import com.ourdate.api.places.PlaceService.MarkerView;
import com.ourdate.api.places.PlaceService.MarkersView;
import com.ourdate.api.places.PlaceService.Partner;
import com.ourdate.api.places.PlaceService.PlaceView;
import com.ourdate.api.places.provider.LatLon;
import com.ourdate.api.places.provider.PlaceCategory;
import com.ourdate.api.places.provider.PlaceRef;
import com.ourdate.api.places.provider.ProviderPlace;
import com.ourdate.api.user.UserProvisioner;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest(controllers = PlaceController.class)
@Import({ SecurityConfig.class, CorsConfig.class })
class PlaceControllerTest {

	static final UUID ANA = UUID.fromString("8f6b2c4e-0d1a-4c55-9a6e-2b1f3c4d5e6f");

	static final UUID BRUNO = UUID.fromString("00000000-0000-0000-0000-00000000000b");

	static final UUID PLACE_ID = UUID.fromString("00000000-0000-0000-0000-0000000000a1");

	static final ProviderPlace SNAPSHOT = new ProviderPlace(new PlaceRef("osm", "N2576273169"), "Starbucks",
			new LatLon(-23.562291, -46.6557866), PlaceCategory.CAFE, "Avenida Paulista, 1499");

	static final Place PLACE = new Place(PLACE_ID, SNAPSHOT, true);

	@Autowired
	MockMvc mvc;

	@MockitoBean
	JwtDecoder jwtDecoder;

	@MockitoBean
	UserProvisioner userProvisioner;

	@MockitoBean
	PlaceService places;

	static RequestPostProcessor ana() {
		return jwt().jwt(j -> j.subject(ANA.toString()));
	}

	static final String UPSERT = """
			{"provider":"osm","providerId":"N2576273169","name":" Starbucks ","lat":-23.562291,"lon":-46.6557866,
			 "category":"CAFE","address":"Avenida Paulista, 1499"}""";

	@Test
	void requiresAToken() throws Exception {
		mvc.perform(get("/api/markers")).andExpect(status().isUnauthorized());
		mvc.perform(post("/api/places").contentType(MediaType.APPLICATION_JSON).content(UPSERT))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void upsertsFromAProviderPlace() throws Exception {
		given(places.upsert(SNAPSHOT)).willReturn(PLACE);

		mvc.perform(post("/api/places").with(ana()).contentType(MediaType.APPLICATION_JSON).content(UPSERT))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.id").value(PLACE_ID.toString()))
			.andExpect(jsonPath("$.providerId").value("N2576273169"))
			.andExpect(jsonPath("$.category").value("CAFE"));
	}

	@Test
	void rejectsBadRefs() throws Exception {
		mvc.perform(post("/api/places").with(ana())
			.contentType(MediaType.APPLICATION_JSON)
			.content(UPSERT.replace("N2576273169", "N1);out;")))
			.andExpect(status().isBadRequest());
		mvc.perform(post("/api/places").with(ana())
			.contentType(MediaType.APPLICATION_JSON)
			.content(UPSERT.replace("-23.562291", "-123")))
			.andExpect(status().isBadRequest());
		verify(places, never()).upsert(any());
	}

	@Test
	void getsAPlaceWithBothPeoplesFlags() throws Exception {
		given(places.get(ANA, PLACE_ID)).willReturn(new PlaceView(PLACE, new Flags(true, false, null, null),
				new Partner(BRUNO, "Bruno", null), new Flags(false, true, null, null)));

		mvc.perform(get("/api/places/{id}", PLACE_ID).with(ana()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.place.name").value("Starbucks"))
			.andExpect(jsonPath("$.mine.favorite").value(true))
			.andExpect(jsonPath("$.mine.wantToGo").value(false))
			.andExpect(jsonPath("$.partner.partner.displayName").value("Bruno"))
			.andExpect(jsonPath("$.partner.wantToGo").value(true));
	}

	@Test
	void unknownPlace() throws Exception {
		given(places.get(ANA, PLACE_ID)).willThrow(PlaceErrors.placeNotFound());

		mvc.perform(get("/api/places/{id}", PLACE_ID).with(ana()))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value(PlaceErrors.PLACE_NOT_FOUND));
	}

	@Test
	void setsFlagsLeavingOmittedOnesAlone() throws Exception {
		given(places.setFlags(eq(ANA), eq(PLACE_ID), eq(true), isNull()))
			.willReturn(new PlaceView(PLACE, new Flags(true, false, null, null), null, null));

		mvc.perform(put("/api/places/{id}/flags", PLACE_ID).with(ana())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"favorite\":true}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.mine.favorite").value(true))
			.andExpect(jsonPath("$.partner").doesNotExist());
	}

	@Test
	void listsMarkers() throws Exception {
		given(places.markers(ANA)).willReturn(new MarkersView(
				List.of(new MarkerView(PLACE, Flags.NONE, new Flags(true, false, null, null))),
				new Partner(BRUNO, "Bruno", "https://x/b.png")));

		mvc.perform(get("/api/markers").with(ana()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.places[0].place.id").value(PLACE_ID.toString()))
			.andExpect(jsonPath("$.places[0].mine.favorite").value(false))
			.andExpect(jsonPath("$.places[0].partner.favorite").value(true))
			.andExpect(jsonPath("$.partner.avatarUrl").value("https://x/b.png"));
	}

}
