package com.ourdate.api.visits;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.ourdate.api.config.CorsConfig;
import com.ourdate.api.config.SecurityConfig;
import com.ourdate.api.places.provider.PlaceCategory;
import com.ourdate.api.user.ActiveUserCheck;
import com.ourdate.api.visits.VisitRepository.Owner;
import com.ourdate.api.visits.VisitRepository.VisibleVisit;
import com.ourdate.api.visits.VisitRepository.Visit;
import com.ourdate.api.visits.VisitRepository.VisitPlace;
import com.ourdate.api.visits.VisitService.VisitInput;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest(controllers = VisitController.class)
@Import({ SecurityConfig.class, CorsConfig.class })
class VisitControllerTest {

	static final UUID ANA = UUID.fromString("8f6b2c4e-0d1a-4c55-9a6e-2b1f3c4d5e6f");

	static final UUID BRUNO = UUID.fromString("00000000-0000-0000-0000-00000000000b");

	static final UUID PLACE_ID = UUID.fromString("00000000-0000-0000-0000-0000000000a1");

	static final UUID VISIT_ID = UUID.fromString("00000000-0000-0000-0000-0000000000f1");

	static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");

	static final VisitPlace PLACE = new VisitPlace(PLACE_ID, "osm", "N2576273169", "Starbucks", -23.56, -46.65,
			PlaceCategory.CAFE, "Avenida Paulista, 1499");

	@Autowired
	MockMvc mvc;

	@MockitoBean
	JwtDecoder jwtDecoder;

	@MockitoBean
	ActiveUserCheck activeUserCheck;

	@MockitoBean
	VisitService visits;

	static RequestPostProcessor ana() {
		return jwt().jwt(j -> j.subject(ANA.toString()));
	}

	static VisibleVisit visit(UUID owner, boolean joint, String visitedOn, Integer rating, String note) {
		return new VisibleVisit(new Visit(VISIT_ID, owner, PLACE_ID, visitedOn == null ? null : VisitedOn.parse(visitedOn),
				joint, joint ? UUID.randomUUID() : null, rating, note, null, NOW, NOW), PLACE,
				new Owner(owner, owner.equals(ANA) ? "Ana" : "Bruno", null), joint);
	}

	@Test
	void requiresAToken() throws Exception {
		mvc.perform(get("/api/visits")).andExpect(status().isUnauthorized());
	}

	@Test
	void logsAVisit() throws Exception {
		given(visits.create(eq(ANA), eq(PLACE_ID), any())).willReturn(visit(ANA, false, "2024-03", 5, "Our first coffee"));

		mvc.perform(post("/api/visits").with(ana())
			.contentType(MediaType.APPLICATION_JSON)
			.content("""
					{"placeId":"%s","visitedOn":"2024-03","withPartner":false,"rating":5,"note":"Our first coffee"}"""
				.formatted(PLACE_ID)))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.id").value(VISIT_ID.toString()))
			.andExpect(jsonPath("$.place.name").value("Starbucks"))
			.andExpect(jsonPath("$.visitedOn").value("2024-03"))
			.andExpect(jsonPath("$.mine").value(true))
			.andExpect(jsonPath("$.joint").value(false))
			.andExpect(jsonPath("$.rating").value(5))
			.andExpect(jsonPath("$.owner.displayName").value("Ana"));
		verify(visits).create(ANA, PLACE_ID, new VisitInput(VisitedOn.parse("2024-03"), false, 5, "Our first coffee"));
	}

	@Test
	void ratingMustBeOneToFive() throws Exception {
		for (String rating : List.of("0", "6")) {
			mvc.perform(post("/api/visits").with(ana())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"placeId\":\"%s\",\"withPartner\":false,\"rating\":%s}".formatted(PLACE_ID, rating)))
				.andExpect(status().isBadRequest());
		}
		mvc.perform(put("/api/visits/{id}", VISIT_ID).with(ana())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"withPartner\":false,\"rating\":9}"))
			.andExpect(status().isBadRequest());
		verify(visits, never()).create(any(), any(), any());
		verify(visits, never()).update(any(), any(), any());
	}

	@Test
	void rejectsMissingFieldsAndBadDates() throws Exception {
		mvc.perform(post("/api/visits").with(ana())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"withPartner\":false}"))
			.andExpect(status().isBadRequest());
		mvc.perform(post("/api/visits").with(ana())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"placeId\":\"%s\",\"withPartner\":false,\"visitedOn\":\"March 2024\"}".formatted(PLACE_ID)))
			.andExpect(status().isBadRequest());
		mvc.perform(post("/api/visits").with(ana())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"placeId\":\"%s\",\"withPartner\":false,\"visitedOn\":\"2024-02-30\"}".formatted(PLACE_ID)))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value(VisitErrors.INVALID_VISIT_DATE));
		verify(visits, never()).create(any(), any(), any());
	}

	@Test
	void withPartnerWhileSoloIsAConflict() throws Exception {
		given(visits.create(eq(ANA), eq(PLACE_ID), any())).willThrow(VisitErrors.partnerRequired());

		mvc.perform(post("/api/visits").with(ana())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"placeId\":\"%s\",\"withPartner\":true}".formatted(PLACE_ID)))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value(VisitErrors.PARTNER_REQUIRED));
	}

	@Test
	void listsVisitsOptionallyForOnePlace() throws Exception {
		given(visits.list(ANA, PLACE_ID)).willReturn(List.of(visit(BRUNO, true, null, 4, "Best pastel")));
		given(visits.list(eq(ANA), isNull())).willReturn(List.of());

		mvc.perform(get("/api/visits").param("placeId", PLACE_ID.toString()).with(ana()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.visits[0].mine").value(false))
			.andExpect(jsonPath("$.visits[0].joint").value(true))
			.andExpect(jsonPath("$.visits[0].owner.displayName").value("Bruno"))
			.andExpect(jsonPath("$.visits[0].note").value("Best pastel"))
			.andExpect(jsonPath("$.visits[0].visitedOn").doesNotExist());
		mvc.perform(get("/api/visits").with(ana())).andExpect(status().isOk()).andExpect(jsonPath("$.visits").isEmpty());
	}

	@Test
	void editsAndDeletesMyVisit() throws Exception {
		given(visits.update(eq(ANA), eq(VISIT_ID), any())).willReturn(visit(ANA, false, "2024", 3, null));

		mvc.perform(put("/api/visits/{id}", VISIT_ID).with(ana())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"visitedOn\":\"2024\",\"withPartner\":false,\"rating\":3}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.visitedOn").value("2024"));
		verify(visits).update(ANA, VISIT_ID, new VisitInput(VisitedOn.parse("2024"), false, 3, null));

		mvc.perform(delete("/api/visits/{id}", VISIT_ID).with(ana())).andExpect(status().isNoContent());
		verify(visits).delete(ANA, VISIT_ID);
	}

	@Test
	void cantChangeSomeoneElsesVisit() throws Exception {
		willThrow(VisitErrors.notVisitOwner()).given(visits).delete(ANA, VISIT_ID);
		given(visits.update(eq(ANA), eq(VISIT_ID), any())).willThrow(VisitErrors.visitNotFound());

		mvc.perform(delete("/api/visits/{id}", VISIT_ID).with(ana()))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value(VisitErrors.NOT_VISIT_OWNER));
		mvc.perform(put("/api/visits/{id}", VISIT_ID).with(ana())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"withPartner\":false}"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value(VisitErrors.VISIT_NOT_FOUND));
	}

}
