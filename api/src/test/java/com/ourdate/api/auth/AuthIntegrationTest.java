package com.ourdate.api.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import org.testcontainers.junit.jupiter.Testcontainers;

/** Sign-up, sign-in and the issued tokens, end to end against a real Postgres. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class AuthIntegrationTest {

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcTemplate jdbc;

	static String uniqueEmail() {
		return "ana-" + UUID.randomUUID() + "@example.com";
	}

	ResultActions signUp(String email, String password, String displayName) throws Exception {
		String name = displayName == null ? "" : ",\"displayName\":\"" + displayName + "\"";
		return mvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON)
			.content("{\"email\":\"%s\",\"password\":\"%s\"%s}".formatted(email, password, name)));
	}

	ResultActions signIn(String email, String password) throws Exception {
		return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
			.content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)));
	}

	static String token(ResultActions result) throws Exception {
		return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.accessToken");
	}

	@Test
	void signUpThenUseTheTokenThenSignInAgain() throws Exception {
		String email = uniqueEmail();

		String fromSignUp = token(signUp(email, "correct horse", "Ana Lima").andExpect(status().isCreated())
			.andExpect(jsonPath("$.expiresAt").exists()));

		mvc.perform(get("/api/me").header("Authorization", "Bearer " + fromSignUp))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.displayName").value("Ana Lima"))
			.andExpect(jsonPath("$.email").value(email));

		String fromSignIn = token(signIn(email.toUpperCase(), "correct horse").andExpect(status().isOk()));
		mvc.perform(get("/api/me").header("Authorization", "Bearer " + fromSignIn)).andExpect(status().isOk());
	}

	@Test
	void storesOnlyAHash() throws Exception {
		String email = uniqueEmail();
		signUp(email, "correct horse", null).andExpect(status().isCreated());

		String hash = jdbc.queryForObject("SELECT password_hash FROM user_credential WHERE email = ?", String.class,
				email);
		assertThat(hash).startsWith("{bcrypt}").doesNotContain("correct horse");
	}

	@Test
	void anEmailCanOnlyBeUsedOnceIgnoringCase() throws Exception {
		String email = uniqueEmail();
		signUp(email, "correct horse", null).andExpect(status().isCreated());
		int usersBefore = jdbc.queryForObject("SELECT count(*) FROM app_user", Integer.class);

		signUp(email.toUpperCase(), "another password", null).andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value(AuthErrors.EMAIL_TAKEN));
		assertThat(jdbc.queryForObject("SELECT count(*) FROM app_user", Integer.class))
			.as("the failed sign-up left no user behind")
			.isEqualTo(usersBefore);
	}

	@Test
	void wrongPasswordIsRejected() throws Exception {
		String email = uniqueEmail();
		signUp(email, "correct horse", null).andExpect(status().isCreated());

		signIn(email, "wrong password").andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value(AuthErrors.INVALID_CREDENTIALS));
		signIn(uniqueEmail(), "correct horse").andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value(AuthErrors.INVALID_CREDENTIALS));
	}

	@Test
	void shortPasswordsAreRejected() throws Exception {
		signUp(uniqueEmail(), "short", null).andExpect(status().isBadRequest());
	}

	@Test
	void deletingTheAccountRemovesTheCredentialAndEndsTheToken() throws Exception {
		String email = uniqueEmail();
		String token = token(signUp(email, "correct horse", null));

		mvc.perform(delete("/api/me").header("Authorization", "Bearer " + token)).andExpect(status().isNoContent());

		mvc.perform(get("/api/me").header("Authorization", "Bearer " + token))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("account_not_found"));
		assertThat(jdbc.queryForObject("SELECT count(*) FROM user_credential WHERE email = ?", Integer.class, email))
			.isZero();
		signIn(email, "correct horse").andExpect(status().isUnauthorized());
		signUp(email, "correct horse", null).andExpect(status().isCreated());
	}

	@Test
	void aForgedTokenIsRejected() throws Exception {
		mvc.perform(get("/api/me").header("Authorization", "Bearer not.a.token")).andExpect(status().isUnauthorized());
	}

}
