package com.ourdate.api.dates;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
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
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Dates: sharing, editing, confirm / cancel and leaving, against a real Postgres. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class DatesIntegrationTest {

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcTemplate jdbc;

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

	static String fields(String title, Instant startsAt, String note, String... placeIds) {
		String stops = String.join(",", Arrays.stream(placeIds).map(id -> "\"" + id + "\"").toList());
		return """
				{"title":"%s","startsAt":"%s","travelMode":"WALK","stopPlaceIds":[%s]%s}"""
			.formatted(title, startsAt, stops, note == null ? "" : ",\"note\":\"" + note + "\"");
	}

	ResultActions createDate(Person who, String body) throws Exception {
		return mvc.perform(post("/api/dates").with(who.token()).contentType(MediaType.APPLICATION_JSON).content(body));
	}

	String date(Person who, String body) throws Exception {
		String response = createDate(who, body).andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return JsonPath.read(response, "$.id");
	}

	String listJson(Person who) throws Exception {
		return mvc.perform(get("/api/dates").with(who.token()))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString();
	}

	static Instant yesterday() {
		return Instant.now().minus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
	}

	static Instant nextWeek() {
		return Instant.now().plus(7, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
	}

	int visitsOfDate(String dateId) {
		return jdbc.queryForObject("SELECT count(*) FROM visit WHERE date_id = ?::uuid", Integer.class, dateId);
	}

	@Test
	void confirmingCreatesOneJointVisitPerPartnerPerStop() throws Exception {
		Person ana = person("Ana");
		Person bruno = person("Bruno");
		couple(ana, bruno);
		String cafe = place(ana, "Menta Café");
		String park = place(ana, "Ibirapuera");
		String id = date(ana, fields("Sunday walk", yesterday(), null, cafe, park));

		mvc.perform(post("/api/dates/{id}/confirm", id).with(bruno.token()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("DONE"))
			.andExpect(jsonPath("$.awaitingConfirmation").value(false));

		assertThat(visitsOfDate(id)).isEqualTo(4);
		for (Person p : List.of(ana, bruno)) {
			assertThat(jdbc.queryForObject(
					"SELECT count(*) FROM visit WHERE date_id = ?::uuid AND user_id = ? AND with_partner", Integer.class,
					id, p.id()))
				.isEqualTo(2);
		}
		// Both see all four as joint visits.
		mvc.perform(get("/api/visits").with(ana.token()))
			.andExpect(jsonPath("$.visits.length()").value(4))
			.andExpect(jsonPath("$.visits[?(@.joint == false)]").isEmpty());

		// Idempotent.
		mvc.perform(post("/api/dates/{id}/confirm", id).with(ana.token())).andExpect(status().isOk());
		assertThat(visitsOfDate(id)).isEqualTo(4);
		// Done dates can't be cancelled or edited.
		mvc.perform(post("/api/dates/{id}/cancel", id).with(ana.token()))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value(DateErrors.DATE_ALREADY_DONE));
		mvc.perform(put("/api/dates/{id}", id).with(ana.token())
			.contentType(MediaType.APPLICATION_JSON)
			.content(fields("Changed", yesterday(), null, cafe))).andExpect(status().isConflict());
	}

	@Test
	void cancellingCreatesNoVisits() throws Exception {
		Person ana = person("Ana");
		Person bruno = person("Bruno");
		couple(ana, bruno);
		String cafe = place(ana, "Menta Café");
		String id = date(ana, fields("Coffee", yesterday(), null, cafe));

		mvc.perform(get("/api/dates/{id}", id).with(bruno.token()))
			.andExpect(jsonPath("$.awaitingConfirmation").value(true));
		mvc.perform(post("/api/dates/{id}/cancel", id).with(bruno.token()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("CANCELLED"));

		assertThat(visitsOfDate(id)).isZero();
		mvc.perform(post("/api/dates/{id}/confirm", id).with(ana.token()))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value(DateErrors.DATE_CANCELLED));
		assertThat(visitsOfDate(id)).isZero();
	}

	@Test
	void aFutureDateCantBeConfirmedYet() throws Exception {
		Person ana = person("Ana");
		String cafe = place(ana, "Menta Café");
		String id = date(ana, fields("Coffee", nextWeek(), null, cafe));

		mvc.perform(post("/api/dates/{id}/confirm", id).with(ana.token()))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value(DateErrors.DATE_NOT_STARTED));
		assertThat(visitsOfDate(id)).isZero();
	}

	@Test
	void bothPartnersSeeAndEditTheDateLastWriteWins() throws Exception {
		Person ana = person("Ana");
		Person bruno = person("Bruno");
		couple(ana, bruno);
		String cafe = place(ana, "Menta Café");
		String park = place(bruno, "Ibirapuera");
		String id = date(ana, fields("Friday", nextWeek(), "Bring a jacket", cafe));

		// Bruno sees the planned stop and reorders / extends it.
		String brunoList = listJson(bruno);
		assertThat(JsonPath.<List<String>>read(brunoList, "$.dates[*].id")).containsExactly(id);
		assertThat(JsonPath.<List<String>>read(brunoList, "$.dates[0].stops[*].place.id")).containsExactly(cafe);

		mvc.perform(put("/api/dates/{id}", id).with(bruno.token())
			.contentType(MediaType.APPLICATION_JSON)
			.content(fields("Friday night", nextWeek(), "I'll book", park, cafe)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.title").value("Friday night"))
			.andExpect(jsonPath("$.updatedBy.id").value(bruno.id().toString()));

		mvc.perform(get("/api/dates/{id}", id).with(ana.token()))
			.andExpect(jsonPath("$.title").value("Friday night"))
			.andExpect(jsonPath("$.shared").value(true))
			.andExpect(jsonPath("$.stops[0].place.id").value(park))
			.andExpect(jsonPath("$.stops[1].place.id").value(cafe))
			// Each person's note is their own: Bruno's edit didn't touch Ana's.
			.andExpect(jsonPath("$.notes.length()").value(2))
			.andExpect(jsonPath("$.notes[?(@.mine == true)].body").value("Bring a jacket"))
			.andExpect(jsonPath("$.notes[?(@.mine == false)].body").value("I'll book"));

		mvc.perform(post("/api/dates/{id}/stops", id).with(ana.token())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"placeId\":\"" + park + "\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.stops.length()").value(3));

		mvc.perform(delete("/api/dates/{id}", id).with(bruno.token())).andExpect(status().isNoContent());
		mvc.perform(get("/api/dates/{id}", id).with(ana.token())).andExpect(status().isNotFound());
	}

	@Test
	void someoneOutsideTheCoupleCantSeeOrEditIt() throws Exception {
		Person ana = person("Ana");
		Person bruno = person("Bruno");
		Person carla = person("Carla");
		couple(ana, bruno);
		String cafe = place(ana, "Menta Café");
		String id = date(ana, fields("Ours", yesterday(), "Private", cafe));

		assertThat(JsonPath.<List<String>>read(listJson(carla), "$.dates[*].id")).isEmpty();
		mvc.perform(get("/api/dates/{id}", id).with(carla.token()))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value(DateErrors.DATE_NOT_FOUND));
		mvc.perform(put("/api/dates/{id}", id).with(carla.token())
			.contentType(MediaType.APPLICATION_JSON)
			.content(fields("Mine now", yesterday(), null, cafe))).andExpect(status().isNotFound());
		mvc.perform(put("/api/dates/{id}/stops", id).with(carla.token())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"placeIds\":[\"" + cafe + "\"]}")).andExpect(status().isNotFound());
		mvc.perform(post("/api/dates/{id}/confirm", id).with(carla.token())).andExpect(status().isNotFound());
		mvc.perform(post("/api/dates/{id}/cancel", id).with(carla.token())).andExpect(status().isNotFound());
		mvc.perform(delete("/api/dates/{id}", id).with(carla.token())).andExpect(status().isNotFound());

		mvc.perform(get("/api/dates/{id}", id).with(ana.token()))
			.andExpect(jsonPath("$.title").value("Ours"))
			.andExpect(jsonPath("$.status").value("PLANNED"));
		assertThat(visitsOfDate(id)).isZero();
	}

	@Test
	void aSoloPersonPlansPersonalDatesAndConfirmingLogsOnlyTheirVisits() throws Exception {
		Person carla = person("Carla");
		String cafe = place(carla, "Menta Café");
		String id = date(carla, fields("Me time", yesterday(), null, cafe, cafe));

		mvc.perform(get("/api/dates/{id}", id).with(carla.token())).andExpect(jsonPath("$.shared").value(false));
		mvc.perform(post("/api/dates/{id}/confirm", id).with(carla.token())).andExpect(status().isOk());

		// The same place twice is one visit.
		assertThat(visitsOfDate(id)).isEqualTo(1);
		assertThat(jdbc.queryForObject("SELECT with_partner FROM visit WHERE date_id = ?::uuid", Boolean.class, id))
			.isFalse();

		// A partner who joins later doesn't see personal dates.
		Person dani = person("Dani");
		couple(carla, dani);
		assertThat(JsonPath.<List<String>>read(listJson(dani), "$.dates[*].id")).isEmpty();
		assertThat(JsonPath.<List<String>>read(listJson(carla), "$.dates[*].id")).containsExactly(id);
	}

	@Test
	void leavingKeepsAPersonalCopyForEachOfUsWithoutThePartnersNotes() throws Exception {
		Person ana = person("Ana");
		Person bruno = person("Bruno");
		couple(ana, bruno);
		String cafe = place(ana, "Menta Café");
		String park = place(ana, "Ibirapuera");
		String done = date(ana, fields("Done", yesterday(), "Ana's memory", cafe, park));
		mvc.perform(put("/api/dates/{id}", done).with(bruno.token())
			.contentType(MediaType.APPLICATION_JSON)
			.content(fields("Done", yesterday(), "Bruno's memory", cafe, park))).andExpect(status().isOk());
		mvc.perform(post("/api/dates/{id}/confirm", done).with(ana.token())).andExpect(status().isOk());
		String planned = date(bruno, fields("Planned", nextWeek(), "Bruno's idea", park));

		mvc.perform(post("/api/couple/leave").with(bruno.token())).andExpect(status().isNoContent());

		// The originals are gone with the couple.
		assertThat(jdbc.queryForObject("SELECT count(*) FROM date_plan WHERE id IN (?::uuid, ?::uuid)", Integer.class,
				done, planned))
			.isZero();

		for (Person p : List.of(ana, bruno)) {
			String list = listJson(p);
			assertThat(JsonPath.<List<String>>read(list, "$.dates[*].title")).containsExactly("Done", "Planned");
			assertThat(JsonPath.<List<Boolean>>read(list, "$.dates[*].shared")).containsOnly(false);
			assertThat(JsonPath.<List<String>>read(list, "$.dates[*].id")).doesNotContain(done, planned);
			assertThat(JsonPath.<String>read(list, "$.dates[0].status")).isEqualTo("DONE");
			assertThat(JsonPath.<List<String>>read(list, "$.dates[0].stops[*].place.id")).containsExactly(cafe, park);
			// Only their own notes survive, and only they wrote them.
			assertThat(JsonPath.<List<String>>read(list, "$.dates[*].notes[*].author.id")).containsOnly(p.id().toString());
			// Their visits from the confirmed date now point at their copy.
			String copyId = JsonPath.read(list, "$.dates[0].id");
			assertThat(jdbc.queryForObject("SELECT count(*) FROM visit WHERE user_id = ? AND date_id = ?::uuid",
					Integer.class, p.id(), copyId))
				.isEqualTo(2);
		}
		assertThat(JsonPath.<List<String>>read(listJson(ana), "$.dates[*].notes[*].body")).containsExactly("Ana's memory");
		assertThat(JsonPath.<List<String>>read(listJson(bruno), "$.dates[*].notes[*].body"))
			.containsExactly("Bruno's memory", "Bruno's idea");
	}

	@Test
	void deletingADateKeepsTheVisitsItCreated() throws Exception {
		Person ana = person("Ana");
		Person bruno = person("Bruno");
		couple(ana, bruno);
		String cafe = place(ana, "Menta Café");
		String id = date(ana, fields("Coffee", yesterday(), null, cafe));
		mvc.perform(post("/api/dates/{id}/confirm", id).with(ana.token())).andExpect(status().isOk());

		mvc.perform(delete("/api/dates/{id}", id).with(ana.token())).andExpect(status().isNoContent());

		assertThat(jdbc.queryForObject("SELECT count(*) FROM visit WHERE user_id IN (?, ?) AND date_id IS NULL",
				Integer.class, ana.id(), bruno.id()))
			.isEqualTo(2);
	}

	@Test
	void theExportHasMyDatesWithOnlyMyNote() throws Exception {
		Person ana = person("Ana");
		Person bruno = person("Bruno");
		couple(ana, bruno);
		String cafe = place(ana, "Menta Café");
		String id = date(ana, fields("Friday", nextWeek(), "Ana's", cafe));
		mvc.perform(put("/api/dates/{id}", id).with(bruno.token())
			.contentType(MediaType.APPLICATION_JSON)
			.content(fields("Friday", nextWeek(), "Bruno's", cafe))).andExpect(status().isOk());

		mvc.perform(get("/api/me/export").with(ana.token()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.sections.dates[0].id").value(id))
			.andExpect(jsonPath("$.sections.dates[0].myNote").value("Ana's"))
			.andExpect(jsonPath("$.sections.dates[0].stops[0].placeId").value(cafe));
	}

}
