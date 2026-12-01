package com.ourdate.api.places;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.jayway.jsonpath.JsonPath;
import com.ourdate.api.TestcontainersConfiguration;
import com.ourdate.api.places.provider.LatLon;
import com.ourdate.api.places.provider.PlaceCategory;
import com.ourdate.api.places.provider.PlaceDetails;
import com.ourdate.api.places.provider.PlaceDetailsProvider;
import com.ourdate.api.places.provider.PlaceRef;
import com.ourdate.api.places.provider.ProviderPlace;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Lazy place creation and favorite / want-to-go visibility against a real Postgres. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class PlacesIntegrationTest {

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	CacheManager caches;

	/** No network in tests: the details lookup answers "unknown" unless a test says otherwise. */
	@MockitoBean
	PlaceDetailsProvider detailsProvider;

	record Person(UUID id, String name) {

		RequestPostProcessor token() {
			return jwt().jwt(j -> j.subject(this.id.toString()).claim("user_metadata", Map.of("full_name", this.name)));
		}

	}

	@BeforeEach
	void clearCaches() {
		caches.getCacheNames().forEach(name -> caches.getCache(name).clear());
	}

	Person person(String name) throws Exception {
		Person p = new Person(UUID.randomUUID(), name);
		mvc.perform(get("/api/me").with(p.token())).andExpect(status().isOk());
		return p;
	}

	static String uniqueOsmId() {
		return "N" + Math.abs(UUID.randomUUID().getMostSignificantBits() % 1_000_000_000_000L);
	}

	static String upsertBody(String providerId, String name) {
		return """
				{"provider":"osm","providerId":"%s","name":"%s","lat":-23.5623,"lon":-46.6558,"category":"CAFE",
				 "address":"Avenida Paulista, 1499"}""".formatted(providerId, name);
	}

	String upsert(Person who, String providerId, String name) throws Exception {
		String body = mvc.perform(post("/api/places").with(who.token())
			.contentType(MediaType.APPLICATION_JSON)
			.content(upsertBody(providerId, name)))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return JsonPath.read(body, "$.id");
	}

	void flag(Person who, String placeId, String json) throws Exception {
		mvc.perform(put("/api/places/{id}/flags", placeId).with(who.token())
			.contentType(MediaType.APPLICATION_JSON)
			.content(json)).andExpect(status().isOk());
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

	List<String> markerPlaceIds(Person who) throws Exception {
		String body = mvc.perform(get("/api/markers").with(who.token()))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return JsonPath.read(body, "$.places[*].place.id");
	}

	@Test
	void createsAPlaceLazilyAndOnlyOnce() throws Exception {
		Person ana = person("Ana");
		Person bruno = person("Bruno");
		String osmId = uniqueOsmId();

		assertThat(jdbc.queryForObject("SELECT count(*) FROM place WHERE provider_id = ?", Integer.class, osmId))
			.isZero();
		String first = upsert(ana, osmId, "Menta Café");
		String again = upsert(bruno, osmId, "Renamed by someone else");

		assertThat(again).isEqualTo(first);
		assertThat(jdbc.queryForObject("SELECT count(*) FROM place WHERE provider_id = ?", Integer.class, osmId))
			.isEqualTo(1);
		mvc.perform(get("/api/places/{id}", first).with(bruno.token()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.place.name").value("Menta Café"))
			.andExpect(jsonPath("$.place.category").value("CAFE"))
			.andExpect(jsonPath("$.mine.favorite").value(false))
			.andExpect(jsonPath("$.partner").doesNotExist());
	}

	@Test
	void usesTheProvidersSnapshotWhenItAnswers() throws Exception {
		Person ana = person("Ana");
		String osmId = uniqueOsmId();
		given(detailsProvider.details(any())).willReturn(Optional.of(new PlaceDetails(new ProviderPlace(
				new PlaceRef("osm", osmId), "Official Name", new LatLon(-23.56, -46.65), PlaceCategory.BAR, null),
				null, null, null)));

		String id = upsert(ana, osmId, "Client Name");

		mvc.perform(get("/api/places/{id}", id).with(ana.token()))
			.andExpect(jsonPath("$.place.name").value("Official Name"))
			.andExpect(jsonPath("$.place.category").value("BAR"));
		assertThat(jdbc.queryForObject("SELECT snapshot_verified FROM place WHERE id = ?::uuid", Boolean.class, id))
			.isTrue();
	}

	@Test
	void favoritesAreVisibleToTheOwnerAndThePartnerOnly() throws Exception {
		Person ana = person("Ana");
		Person bruno = person("Bruno");
		Person carla = person("Carla");
		// Set before the couple exists: the partner still sees it once they pair up.
		String cafe = upsert(ana, uniqueOsmId(), "Menta Café");
		flag(ana, cafe, "{\"favorite\":true}");
		couple(ana, bruno);
		String park = upsert(bruno, uniqueOsmId(), "Parque");
		flag(bruno, park, "{\"wantToGo\":true}");

		assertThat(markerPlaceIds(ana)).containsExactlyInAnyOrder(cafe, park);
		assertThat(markerPlaceIds(bruno)).containsExactlyInAnyOrder(cafe, park);
		assertThat(markerPlaceIds(carla)).isEmpty();

		mvc.perform(get("/api/places/{id}", cafe).with(bruno.token()))
			.andExpect(jsonPath("$.mine.favorite").value(false))
			.andExpect(jsonPath("$.partner.partner.displayName").value("Ana"))
			.andExpect(jsonPath("$.partner.favorite").value(true))
			.andExpect(jsonPath("$.partner.wantToGo").value(false));
		mvc.perform(get("/api/markers").with(ana.token()))
			.andExpect(jsonPath("$.partner.displayName").value("Bruno"));
		// A third person can open the place but sees nobody's flags.
		mvc.perform(get("/api/places/{id}", cafe).with(carla.token()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.mine.favorite").value(false))
			.andExpect(jsonPath("$.partner").doesNotExist());
	}

	@Test
	void leavingHidesTheExPartnersFlagsButKeepsMine() throws Exception {
		Person ana = person("Ana");
		Person bruno = person("Bruno");
		couple(ana, bruno);
		String mine = upsert(ana, uniqueOsmId(), "Mine");
		String theirs = upsert(bruno, uniqueOsmId(), "Theirs");
		flag(ana, mine, "{\"favorite\":true,\"wantToGo\":true}");
		flag(bruno, theirs, "{\"favorite\":true}");

		mvc.perform(post("/api/couple/leave").with(ana.token())).andExpect(status().isNoContent());

		assertThat(markerPlaceIds(ana)).containsExactly(mine);
		assertThat(markerPlaceIds(bruno)).containsExactly(theirs);
		mvc.perform(get("/api/places/{id}", mine).with(bruno.token()))
			.andExpect(jsonPath("$.partner").doesNotExist());
	}

	@Test
	void flagsAreIndependentAndRowsGoAwayWhenBothAreOff() throws Exception {
		Person ana = person("Ana");
		String id = upsert(ana, uniqueOsmId(), "Cinema");

		flag(ana, id, "{\"favorite\":true}");
		flag(ana, id, "{\"wantToGo\":true}");
		mvc.perform(get("/api/places/{id}", id).with(ana.token()))
			.andExpect(jsonPath("$.mine.favorite").value(true))
			.andExpect(jsonPath("$.mine.wantToGo").value(true));

		flag(ana, id, "{\"favorite\":false}");
		mvc.perform(get("/api/places/{id}", id).with(ana.token()))
			.andExpect(jsonPath("$.mine.favorite").value(false))
			.andExpect(jsonPath("$.mine.wantToGo").value(true));

		flag(ana, id, "{\"wantToGo\":false}");
		assertThat(jdbc.queryForObject("SELECT count(*) FROM user_place WHERE user_id = ?", Integer.class, ana.id()))
			.isZero();
		assertThat(markerPlaceIds(ana)).isEmpty();
	}

	@Test
	void unknownPlaceIs404() throws Exception {
		Person ana = person("Ana");
		mvc.perform(put("/api/places/{id}/flags", UUID.randomUUID()).with(ana.token())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"favorite\":true}"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value(PlaceErrors.PLACE_NOT_FOUND));
	}

	@Test
	void exportHasOnlyMyFlagsAndDeletionRemovesThem() throws Exception {
		Person ana = person("Ana");
		Person bruno = person("Bruno");
		couple(ana, bruno);
		String mine = upsert(ana, uniqueOsmId(), "Mine");
		String theirs = upsert(bruno, uniqueOsmId(), "Theirs");
		flag(ana, mine, "{\"favorite\":true}");
		flag(bruno, theirs, "{\"wantToGo\":true}");

		mvc.perform(get("/api/me/export").with(ana.token()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.sections.places.length()").value(1))
			.andExpect(jsonPath("$.sections.places[0].placeId").value(mine))
			.andExpect(jsonPath("$.sections.places[0].name").value("Mine"))
			.andExpect(jsonPath("$.sections.places[0].favorite").value(true))
			.andExpect(jsonPath("$.sections.places[0].favoritedAt").isNotEmpty());

		mvc.perform(delete("/api/me").with(ana.token())).andExpect(status().isNoContent());

		assertThat(jdbc.queryForObject("SELECT count(*) FROM user_place WHERE user_id = ?", Integer.class, ana.id()))
			.isZero();
		assertThat(markerPlaceIds(bruno)).containsExactly(theirs);
		// The shared place itself stays (it holds no personal data).
		assertThat(jdbc.queryForObject("SELECT count(*) FROM place WHERE id = ?::uuid", Integer.class, mine))
			.isEqualTo(1);
	}

}
