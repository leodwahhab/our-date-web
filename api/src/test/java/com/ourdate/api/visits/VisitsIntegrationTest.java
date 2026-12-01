package com.ourdate.api.visits;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.jayway.jsonpath.JsonPath;
import com.ourdate.api.TestcontainersConfiguration;
import com.ourdate.api.places.provider.PlaceDetailsProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Visits and their visibility (solo vs joint, before and after leaving) against a real Postgres. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class VisitsIntegrationTest {

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	VisitService visitService;

	/** No network in tests: places keep the client's snapshot. */
	@MockitoBean
	PlaceDetailsProvider detailsProvider;

	record Person(UUID id, String name) {

		RequestPostProcessor token() {
			return jwt().jwt(j -> j.subject(this.id.toString()).claim("user_metadata", Map.of("full_name", this.name)));
		}

	}

	Person person(String name) throws Exception {
		Person p = new Person(UUID.randomUUID(), name);
		mvc.perform(get("/api/me").with(p.token())).andExpect(status().isOk());
		return p;
	}

	String place(Person who, String name) throws Exception {
		String osmId = "N" + Math.abs(UUID.randomUUID().getMostSignificantBits() % 1_000_000_000_000L);
		String body = mvc.perform(post("/api/places").with(who.token())
			.contentType(MediaType.APPLICATION_JSON)
			.content("""
					{"provider":"osm","providerId":"%s","name":"%s","lat":-23.5623,"lon":-46.6558,"category":"CAFE"}"""
				.formatted(osmId, name)))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return JsonPath.read(body, "$.id");
	}

	void couple(Person a, Person b) throws Exception {
		String body = mvc.perform(post("/api/couple").with(a.token()))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		String code = JsonPath.read(body, "$.invite.code");
		mvc.perform(post("/api/couple/join").with(b.token())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"code\":\"" + code + "\"}")).andExpect(status().isOk());
	}

	void leave(Person who) throws Exception {
		mvc.perform(post("/api/couple/leave").with(who.token())).andExpect(status().isNoContent());
	}

	ResultActions logVisit(Person who, String placeId, String fields) throws Exception {
		return mvc.perform(post("/api/visits").with(who.token())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"placeId\":\"" + placeId + "\"," + fields + "}"));
	}

	String visit(Person who, String placeId, String fields) throws Exception {
		String body = logVisit(who, placeId, fields).andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return JsonPath.read(body, "$.id");
	}

	List<String> visibleIds(Person who) throws Exception {
		String body = mvc.perform(get("/api/visits").with(who.token()))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return JsonPath.read(body, "$.visits[*].id");
	}

	@Test
	void aSoloVisitNeverAppearsInThePartnersResponses() throws Exception {
		Person ana = person("Ana");
		Person bruno = person("Bruno");
		couple(ana, bruno);
		String cafe = place(ana, "Menta Café");

		String solo = visit(ana, cafe, "\"withPartner\":false,\"rating\":5,\"note\":\"Went alone, loved it\"");

		assertThat(visibleIds(ana)).containsExactly(solo);
		assertThat(visibleIds(bruno)).isEmpty();
		mvc.perform(get("/api/visits").param("placeId", cafe).with(bruno.token()))
			.andExpect(jsonPath("$.visits").isEmpty());
		// Not even by id: the partner can't tell it exists.
		mvc.perform(delete("/api/visits/{id}", solo).with(bruno.token()))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value(VisitErrors.VISIT_NOT_FOUND));
	}

	@Test
	void aJointVisitAppearsForBothWithItsNote() throws Exception {
		Person ana = person("Ana");
		Person bruno = person("Bruno");
		Person carla = person("Carla");
		couple(ana, bruno);
		String cafe = place(ana, "Menta Café");

		String joint = visit(ana, cafe, "\"visitedOn\":\"2024-03\",\"withPartner\":true,\"rating\":4,\"note\":\"Our spot\"");

		mvc.perform(get("/api/visits").param("placeId", cafe).with(bruno.token()))
			.andExpect(jsonPath("$.visits[0].id").value(joint))
			.andExpect(jsonPath("$.visits[0].mine").value(false))
			.andExpect(jsonPath("$.visits[0].joint").value(true))
			.andExpect(jsonPath("$.visits[0].note").value("Our spot"))
			.andExpect(jsonPath("$.visits[0].visitedOn").value("2024-03"))
			.andExpect(jsonPath("$.visits[0].owner.displayName").value("Ana"));
		mvc.perform(get("/api/visits").with(ana.token()))
			.andExpect(jsonPath("$.visits[0].mine").value(true))
			.andExpect(jsonPath("$.visits[0].joint").value(true));
		assertThat(visibleIds(carla)).isEmpty();
	}

	@Test
	void afterLeavingEachKeepsTheirOwnAndCantSeeTheOthers() throws Exception {
		Person ana = person("Ana");
		Person bruno = person("Bruno");
		couple(ana, bruno);
		String cafe = place(ana, "Menta Café");
		String anas = visit(ana, cafe, "\"withPartner\":true,\"rating\":5,\"note\":\"Ana's note\"");
		String brunos = visit(bruno, cafe, "\"withPartner\":true,\"rating\":3,\"note\":\"Bruno's note\"");
		assertThat(visibleIds(ana)).containsExactlyInAnyOrder(anas, brunos);

		leave(bruno);

		assertThat(visibleIds(ana)).containsExactly(anas);
		assertThat(visibleIds(bruno)).containsExactly(brunos);
		// Kept as they were (no data changed), but no longer joint for anyone.
		mvc.perform(get("/api/visits").with(ana.token()))
			.andExpect(jsonPath("$.visits[0].withPartner").value(true))
			.andExpect(jsonPath("$.visits[0].joint").value(false))
			.andExpect(jsonPath("$.visits[0].note").value("Ana's note"));

		// A new partner never sees visits made with someone else.
		Person carla = person("Carla");
		couple(ana, carla);
		assertThat(visibleIds(carla)).isEmpty();
		// Editing the old visit keeps it tied to the old couple.
		mvc.perform(put("/api/visits/{id}", anas).with(ana.token())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"withPartner\":true,\"rating\":4}")).andExpect(status().isOk());
		assertThat(visibleIds(carla)).isEmpty();
	}

	@Test
	void ratingRangeIsEnforced() throws Exception {
		Person ana = person("Ana");
		String cafe = place(ana, "Menta Café");

		logVisit(ana, cafe, "\"withPartner\":false,\"rating\":0").andExpect(status().isBadRequest());
		logVisit(ana, cafe, "\"withPartner\":false,\"rating\":6").andExpect(status().isBadRequest());
		logVisit(ana, cafe, "\"withPartner\":false,\"rating\":1").andExpect(status().isCreated());
		logVisit(ana, cafe, "\"withPartner\":false").andExpect(jsonPath("$.rating").doesNotExist());
		// The database backs it up.
		assertThatThrownBy(() -> jdbc.update(
				"INSERT INTO visit (id, user_id, place_id, rating) VALUES (?, ?, ?::uuid, 7)", UUID.randomUUID(),
				ana.id(), cafe))
			.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void onlyTheOwnerCanEditOrDelete() throws Exception {
		Person ana = person("Ana");
		Person bruno = person("Bruno");
		couple(ana, bruno);
		String cafe = place(ana, "Menta Café");
		String joint = visit(ana, cafe, "\"withPartner\":true,\"rating\":4");

		mvc.perform(put("/api/visits/{id}", joint).with(bruno.token())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"withPartner\":true,\"rating\":1}"))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value(VisitErrors.NOT_VISIT_OWNER));
		mvc.perform(delete("/api/visits/{id}", joint).with(bruno.token())).andExpect(status().isForbidden());

		mvc.perform(put("/api/visits/{id}", joint).with(ana.token())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"visitedOn\":\"2023\",\"withPartner\":false,\"rating\":2,\"note\":\"Changed my mind\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.rating").value(2))
			.andExpect(jsonPath("$.visitedOn").value("2023"))
			.andExpect(jsonPath("$.joint").value(false));
		// Switched to solo: gone from the partner's view.
		assertThat(visibleIds(bruno)).isEmpty();

		mvc.perform(delete("/api/visits/{id}", joint).with(ana.token())).andExpect(status().isNoContent());
		assertThat(visibleIds(ana)).isEmpty();
	}

	@Test
	void withPartnerNeedsAPartner() throws Exception {
		Person ana = person("Ana");
		String cafe = place(ana, "Menta Café");

		logVisit(ana, cafe, "\"withPartner\":true").andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value(VisitErrors.PARTNER_REQUIRED));
		logVisit(ana, UUID.randomUUID().toString(), "\"withPartner\":false").andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value(VisitErrors.PLACE_NOT_FOUND));
	}

	@Test
	void theExportHasOnlyMyOwnVisits() throws Exception {
		Person ana = person("Ana");
		Person bruno = person("Bruno");
		couple(ana, bruno);
		String cafe = place(ana, "Menta Café");
		String anas = visit(ana, cafe, "\"withPartner\":true,\"note\":\"Ana's note\"");
		visit(bruno, cafe, "\"withPartner\":true,\"note\":\"Bruno's note\"");

		mvc.perform(get("/api/me/export").with(ana.token()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.sections.visits.length()").value(1))
			.andExpect(jsonPath("$.sections.visits[0].id").value(anas))
			.andExpect(jsonPath("$.sections.visits[0].note").value("Ana's note"));
	}

	@Test
	void deletingMyAccountDeletesMyVisitsOnly() throws Exception {
		Person ana = person("Ana");
		Person bruno = person("Bruno");
		couple(ana, bruno);
		String cafe = place(ana, "Menta Café");
		visit(ana, cafe, "\"withPartner\":true");
		String brunos = visit(bruno, cafe, "\"withPartner\":true");

		mvc.perform(delete("/api/me").with(ana.token())).andExpect(status().isNoContent());

		assertThat(jdbc.queryForObject("SELECT count(*) FROM visit WHERE user_id = ?", Integer.class, ana.id()))
			.isZero();
		assertThat(visibleIds(bruno)).containsExactly(brunos);
	}

	@Test
	void aConfirmedDateCreatesJointVisitsForBothOnce() throws Exception {
		Person ana = person("Ana");
		Person bruno = person("Bruno");
		couple(ana, bruno);
		UUID cafe = UUID.fromString(place(ana, "Menta Café"));
		UUID park = UUID.fromString(place(ana, "Parque"));
		// visit.date_id references date_plan (V5).
		UUID date = UUID.randomUUID();
		jdbc.update("""
				INSERT INTO date_plan (id, couple_id, title, starts_at, travel_mode)
				SELECT ?, couple_id, 'Our date', now(), 'WALK' FROM couple_member WHERE user_id = ?
				""", date, ana.id());
		LocalDate day = LocalDate.of(2026, 11, 28);

		assertThat(visitService.createJointVisits(bruno.id(), date, List.of(cafe, park), day)).hasSize(4);
		assertThat(visitService.createJointVisits(ana.id(), date, List.of(cafe, park), day)).isEmpty();

		assertThat(visibleIds(ana)).hasSize(4);
		assertThat(visibleIds(bruno)).hasSize(4);
		mvc.perform(get("/api/visits").param("placeId", cafe.toString()).with(ana.token()))
			.andExpect(jsonPath("$.visits[0].joint").value(true))
			.andExpect(jsonPath("$.visits[0].visitedOn").value("2026-11-28"));
	}

}
