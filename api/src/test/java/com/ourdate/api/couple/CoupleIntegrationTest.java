package com.ourdate.api.couple;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.UUID;

import com.jayway.jsonpath.JsonPath;
import com.ourdate.api.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Create, invite and join through the HTTP API against a real Postgres. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class CoupleIntegrationTest {

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	PartnerLookup partners;

	static RequestPostProcessor as(UUID id, String name) {
		return jwt().jwt(j -> j.subject(id.toString()).claim("user_metadata", Map.of("full_name", name)));
	}

	record Person(UUID id, String name) {

		RequestPostProcessor token() {
			return as(this.id, this.name);
		}

	}

	Person person(String name) {
		return new Person(UUID.randomUUID(), name);
	}

	/** Creates a couple for {@code creator} and returns its invite code. */
	String createCouple(Person creator) throws Exception {
		String body = mvc.perform(post("/api/couple").with(creator.token()))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return JsonPath.read(body, "$.invite.code");
	}

	ResultActions join(Person person, String code) throws Exception {
		return mvc.perform(post("/api/couple/join").with(person.token())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"code\":\"" + code + "\"}"));
	}

	@Test
	void createInviteAndJoin() throws Exception {
		Person ana = person("Ana Lima");
		Person bruno = person("Bruno Souza");
		String code = createCouple(ana);
		mvc.perform(get("/api/couple").with(ana.token()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.partner").doesNotExist())
			.andExpect(jsonPath("$.invite.code").value(code))
			.andExpect(jsonPath("$.invite.expired").value(false));

		mvc.perform(get("/api/invites/" + code.toLowerCase()).with(bruno.token()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.inviter.displayName").value("Ana Lima"));

		join(bruno, code.substring(0, 4) + "-" + code.substring(4)).andExpect(status().isOk())
			.andExpect(jsonPath("$.partner.displayName").value("Ana Lima"))
			.andExpect(jsonPath("$.invite").doesNotExist());

		mvc.perform(get("/api/couple").with(ana.token()))
			.andExpect(jsonPath("$.partner.id").value(bruno.id().toString()))
			.andExpect(jsonPath("$.partner.displayName").value("Bruno Souza"))
			.andExpect(jsonPath("$.invite").doesNotExist());
		assertThat(partners.partnerOf(ana.id())).contains(bruno.id());
		assertThat(partners.partnerOf(bruno.id())).contains(ana.id());
		assertThat(partners.arePartners(ana.id(), bruno.id())).isTrue();
		assertThat(partners.coupleIdOf(ana.id())).isEqualTo(partners.coupleIdOf(bruno.id()));
	}

	@Test
	void aSoloUserHasNoCouple() throws Exception {
		Person carla = person("Carla");
		mvc.perform(get("/api/couple").with(carla.token()))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value(CoupleErrors.NOT_IN_COUPLE));
		assertThat(partners.partnerOf(carla.id())).isEmpty();
		assertThat(partners.coupleIdOf(carla.id())).isEmpty();
	}

	@Test
	void aSecondCoupleForTheSameUserIsRejected() throws Exception {
		Person ana = person("Ana");
		createCouple(ana);

		mvc.perform(post("/api/couple").with(ana.token()))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value(CoupleErrors.ALREADY_IN_COUPLE));
		assertThat(jdbc.queryForObject("SELECT count(*) FROM couple_member WHERE user_id = ?", Integer.class,
				ana.id())).isEqualTo(1);
	}

	@Test
	void joiningWhileInAnotherCoupleIsRejected() throws Exception {
		Person ana = person("Ana");
		Person bruno = person("Bruno");
		String anasCode = createCouple(ana);
		createCouple(bruno);

		join(bruno, anasCode).andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value(CoupleErrors.ALREADY_IN_COUPLE))
			.andExpect(jsonPath("$.detail").value("Leave your current couple first."));
		join(ana, anasCode).andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value(CoupleErrors.ALREADY_IN_THIS_COUPLE));
	}

	@Test
	void anExpiredInviteFails() throws Exception {
		Person ana = person("Ana");
		Person bruno = person("Bruno");
		String code = createCouple(ana);
		jdbc.update("UPDATE invite SET expires_at = now() - interval '1 minute' WHERE code = ?", code);

		mvc.perform(get("/api/couple").with(ana.token())).andExpect(jsonPath("$.invite.expired").value(true));
		mvc.perform(get("/api/invites/" + code).with(bruno.token()))
			.andExpect(status().isGone())
			.andExpect(jsonPath("$.code").value(CoupleErrors.INVITE_EXPIRED));
		join(bruno, code).andExpect(status().isGone()).andExpect(jsonPath("$.code").value(CoupleErrors.INVITE_EXPIRED));
		assertThat(partners.partnerOf(ana.id())).isEmpty();
	}

	@Test
	void aRegeneratedInviteReplacesTheOldCode() throws Exception {
		Person ana = person("Ana");
		Person bruno = person("Bruno");
		String oldCode = createCouple(ana);

		String body = mvc.perform(post("/api/couple/invite").with(ana.token()))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString();
		String newCode = JsonPath.read(body, "$.invite.code");

		assertThat(newCode).isNotEqualTo(oldCode);
		join(bruno, oldCode).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value(CoupleErrors.INVITE_NOT_FOUND));
		join(bruno, newCode).andExpect(status().isOk());
		mvc.perform(post("/api/couple/invite").with(ana.token()))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value(CoupleErrors.COUPLE_FULL));
	}

	@Test
	void aUsedInviteCannotBeReusedAndAThirdMemberCannotJoin() throws Exception {
		Person ana = person("Ana");
		Person bruno = person("Bruno");
		Person carla = person("Carla");
		String code = createCouple(ana);
		join(bruno, code).andExpect(status().isOk());

		join(carla, code).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value(CoupleErrors.INVITE_NOT_FOUND));

		// Even with a live invite row (e.g. written by hand), the couple stays at two.
		UUID coupleId = partners.coupleIdOf(ana.id()).orElseThrow();
		jdbc.update("INSERT INTO invite (code, couple_id, created_by, expires_at) "
				+ "VALUES ('ZZZZZZZZ', ?, ?, now() + interval '1 day')", coupleId, ana.id());
		join(carla, "ZZZZZZZZ").andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value(CoupleErrors.COUPLE_FULL));
		assertThat(jdbc.queryForObject("SELECT count(*) FROM couple_member WHERE couple_id = ?", Integer.class,
				coupleId)).isEqualTo(2);
		assertThat(partners.coupleIdOf(carla.id())).isEmpty();
	}

	@Test
	void anUnknownCodeFails() throws Exception {
		Person bruno = person("Bruno");
		join(bruno, "WXYZWXYZ").andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value(CoupleErrors.INVITE_NOT_FOUND));
		mvc.perform(get("/api/invites/not-a-code").with(bruno.token()))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value(CoupleErrors.INVITE_NOT_FOUND));
	}

}
