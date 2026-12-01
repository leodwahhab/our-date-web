package com.ourdate.api.couple;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import com.jayway.jsonpath.JsonPath;
import com.ourdate.api.TestcontainersConfiguration;
import com.ourdate.api.couple.CoupleLeaveListener.CoupleDissolution;
import com.ourdate.api.couple.CoupleLeaveListener.CoupleDissolution.Reason;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Leaving, account deletion and the data export against a real Postgres. */
@Import({ TestcontainersConfiguration.class, CoupleLeaveIntegrationTest.ListenerConfig.class })
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class CoupleLeaveIntegrationTest {

	/** Stands in for dates/visits: records each dissolution and what still existed at that moment. */
	static class RecordingLeaveListener implements CoupleLeaveListener {

		final JdbcTemplate jdbc;

		final List<CoupleDissolution> calls = new CopyOnWriteArrayList<>();

		final List<Integer> membersSeen = new CopyOnWriteArrayList<>();

		final List<Integer> leavingUserRowsSeen = new CopyOnWriteArrayList<>();

		RecordingLeaveListener(JdbcTemplate jdbc) {
			this.jdbc = jdbc;
		}

		@Override
		public void beforeCoupleDissolved(CoupleDissolution dissolution) {
			calls.add(dissolution);
			membersSeen.add(jdbc.queryForObject("SELECT count(*) FROM couple_member WHERE couple_id = ?",
					Integer.class, dissolution.coupleId()));
			leavingUserRowsSeen.add(jdbc.queryForObject("SELECT count(*) FROM app_user WHERE id = ?", Integer.class,
					dissolution.leavingUserId()));
		}

	}

	@TestConfiguration(proxyBeanMethods = false)
	static class ListenerConfig {

		@Bean
		RecordingLeaveListener recordingLeaveListener(JdbcTemplate jdbc) {
			return new RecordingLeaveListener(jdbc);
		}

	}

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	PartnerLookup partners;

	@Autowired
	RecordingLeaveListener listener;

	record Person(UUID id, String name) {

		RequestPostProcessor token() {
			return jwt().jwt(j -> j.subject(this.id.toString()).claim("user_metadata", Map.of("full_name", this.name)));
		}

	}

	@BeforeEach
	void reset() {
		listener.calls.clear();
		listener.membersSeen.clear();
		listener.leavingUserRowsSeen.clear();
	}

	Person person(String name) {
		return new Person(UUID.randomUUID(), name);
	}

	String createCouple(Person creator) throws Exception {
		String body = mvc.perform(post("/api/couple").with(creator.token()))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return JsonPath.read(body, "$.invite.code");
	}

	UUID couple(Person ana, Person bruno) throws Exception {
		String code = createCouple(ana);
		mvc.perform(post("/api/couple/join").with(bruno.token())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"code\":\"" + code + "\"}")).andExpect(status().isOk());
		return partners.coupleIdOf(ana.id()).orElseThrow();
	}

	int count(String sql, Object... args) {
		return jdbc.queryForObject(sql, Integer.class, args);
	}

	@Test
	void leavingDissolvesTheCoupleForBothAndKeepsEachPerson() throws Exception {
		Person ana = person("Ana");
		Person bruno = person("Bruno");
		UUID coupleId = couple(ana, bruno);

		mvc.perform(post("/api/couple/leave").with(bruno.token())).andExpect(status().isNoContent());

		assertThat(listener.calls).containsExactly(
				new CoupleDissolution(coupleId, bruno.id(), List.of(ana.id(), bruno.id()), Reason.LEFT));
		assertThat(listener.membersSeen).as("listeners run before the couple is deleted").containsExactly(2);
		for (Person p : List.of(ana, bruno)) {
			mvc.perform(get("/api/couple").with(p.token()))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value(CoupleErrors.NOT_IN_COUPLE));
			assertThat(partners.partnerOf(p.id())).isEmpty();
			assertThat(count("SELECT count(*) FROM app_user WHERE id = ?", p.id())).isEqualTo(1);
		}
		assertThat(count("SELECT count(*) FROM couple WHERE id = ?", coupleId)).isZero();
		assertThat(partners.arePartners(ana.id(), bruno.id())).isFalse();

		// Leaving again: nothing to leave.
		mvc.perform(post("/api/couple/leave").with(ana.token()))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value(CoupleErrors.NOT_IN_COUPLE));
	}

	@Test
	void nothingIsInheritedByAFuturePartner() throws Exception {
		Person ana = person("Ana");
		Person bruno = person("Bruno");
		Person carla = person("Carla");
		UUID first = couple(ana, bruno);
		mvc.perform(post("/api/couple/leave").with(ana.token())).andExpect(status().isNoContent());

		UUID second = couple(bruno, carla);

		assertThat(second).isNotEqualTo(first);
		assertThat(partners.partnerOf(bruno.id())).contains(carla.id());
		assertThat(partners.partnerOf(ana.id())).isEmpty();
	}

	@Test
	void theSoleMemberLeavingDeletesTheCoupleAndItsInvite() throws Exception {
		Person ana = person("Ana");
		Person bruno = person("Bruno");
		String code = createCouple(ana);
		UUID coupleId = partners.coupleIdOf(ana.id()).orElseThrow();

		mvc.perform(post("/api/couple/leave").with(ana.token())).andExpect(status().isNoContent());

		assertThat(listener.calls).containsExactly(new CoupleDissolution(coupleId, ana.id(), List.of(ana.id()), Reason.LEFT));
		assertThat(count("SELECT count(*) FROM couple WHERE id = ?", coupleId)).isZero();
		assertThat(count("SELECT count(*) FROM invite WHERE code = ?", code)).isZero();
		mvc.perform(post("/api/couple/join").with(bruno.token())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"code\":\"" + code + "\"}"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value(CoupleErrors.INVITE_NOT_FOUND));
	}

	@Test
	void accountDeletionLeavesTheCoupleFirst() throws Exception {
		Person ana = person("Ana");
		Person bruno = person("Bruno");
		UUID coupleId = couple(ana, bruno);

		mvc.perform(delete("/api/me").with(ana.token())).andExpect(status().isNoContent());

		assertThat(listener.calls).containsExactly(
				new CoupleDissolution(coupleId, ana.id(), List.of(ana.id(), bruno.id()), Reason.ACCOUNT_DELETED));
		assertThat(listener.leavingUserRowsSeen).as("the couple is left while the user still exists").containsExactly(1);
		assertThat(count("SELECT count(*) FROM app_user WHERE id = ?", ana.id())).isZero();
		assertThat(count("SELECT count(*) FROM couple WHERE id = ?", coupleId)).isZero();
		mvc.perform(get("/api/couple").with(bruno.token())).andExpect(status().isNotFound());
		assertThat(count("SELECT count(*) FROM app_user WHERE id = ?", bruno.id())).isEqualTo(1);
	}

	@Test
	void accountDeletionOfASoloUserWorks() throws Exception {
		Person ana = person("Ana");
		mvc.perform(get("/api/me").with(ana.token())).andExpect(status().isOk());

		mvc.perform(delete("/api/me").with(ana.token())).andExpect(status().isNoContent());

		assertThat(listener.calls).isEmpty();
		assertThat(count("SELECT count(*) FROM app_user WHERE id = ?", ana.id())).isZero();
	}

	@Test
	void exportContainsOnlyMyProfileAndMembership() throws Exception {
		Person ana = person("Ana Lima");
		Person bruno = person("Bruno Souza");
		UUID coupleId = couple(ana, bruno);

		mvc.perform(get("/api/me/export").with(bruno.token()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.format").value("ourdate-export/1"))
			.andExpect(jsonPath("$.sections.profile.id").value(bruno.id().toString()))
			.andExpect(jsonPath("$.sections.profile.displayName").value("Bruno Souza"))
			.andExpect(jsonPath("$.sections.couple.coupleId").value(coupleId.toString()))
			.andExpect(jsonPath("$.sections.couple.role").value("partner"))
			.andExpect(jsonPath("$.sections.couple.partnerDisplayName").value("Ana Lima"));

		Person carla = person("Carla");
		mvc.perform(get("/api/me/export").with(carla.token()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.sections.profile.displayName").value("Carla"))
			.andExpect(jsonPath("$.sections.couple").doesNotExist());
	}

}
