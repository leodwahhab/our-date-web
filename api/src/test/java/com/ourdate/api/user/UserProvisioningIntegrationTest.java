package com.ourdate.api.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import com.ourdate.api.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.junit.jupiter.Testcontainers;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class UserProvisioningIntegrationTest {

	@Autowired
	MockMvc mvc;

	@Autowired
	UserProvisioner provisioner;

	@Autowired
	JdbcTemplate jdbc;

	static RequestPostProcessor googleUser(UUID id) {
		return jwt().jwt(j -> j.subject(id.toString())
			.claim("email", "ana@example.com")
			.claim("user_metadata",
					Map.of("full_name", "Ana Lima", "avatar_url", "https://lh3.googleusercontent.com/a/x")));
	}

	int rowCount(UUID id) {
		return jdbc.queryForObject("SELECT count(*) FROM app_user WHERE id = ?", Integer.class, id);
	}

	@Test
	void firstRequestProvisionsTheUserOnce() throws Exception {
		UUID id = UUID.randomUUID();

		mvc.perform(get("/api/me").with(googleUser(id)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.id").value(id.toString()))
			.andExpect(jsonPath("$.displayName").value("Ana Lima"))
			.andExpect(jsonPath("$.avatarUrl").value("https://lh3.googleusercontent.com/a/x"))
			.andExpect(jsonPath("$.createdAt").exists());
		mvc.perform(get("/api/me").with(googleUser(id))).andExpect(status().isOk());

		assertThat(rowCount(id)).isEqualTo(1);
	}

	@Test
	void renamedUserKeepsTheNewNameOnLaterRequests() throws Exception {
		UUID id = UUID.randomUUID();

		mvc.perform(patch("/api/me").with(googleUser(id)).contentType(MediaType.APPLICATION_JSON)
				.content("{\"displayName\":\" Aninha \"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.displayName").value("Aninha"));

		// The token still says "Ana Lima"; provisioning must not overwrite the chosen name.
		mvc.perform(get("/api/me").with(googleUser(id)))
			.andExpect(jsonPath("$.displayName").value("Aninha"));
	}

	@Test
	void concurrentFirstRequestsProvisionOneRow() throws Exception {
		UUID id = UUID.randomUUID();
		Jwt token = Jwt.withTokenValue("t").header("alg", "ES256").subject(id.toString())
			.claim("email", "bruno@example.com").build();
		int threads = 8;
		CountDownLatch start = new CountDownLatch(1);
		ExecutorService pool = Executors.newFixedThreadPool(threads);
		try {
			List<Future<?>> results = new ArrayList<>();
			for (int i = 0; i < threads; i++) {
				results.add(pool.submit(() -> {
					start.await();
					provisioner.ensureProvisioned(token);
					return null;
				}));
			}
			start.countDown();
			for (Future<?> result : results) {
				result.get(30, TimeUnit.SECONDS); // rethrows any failure
			}
		}
		finally {
			pool.shutdownNow();
		}

		assertThat(rowCount(id)).isEqualTo(1);
		assertThat(jdbc.queryForObject("SELECT display_name FROM app_user WHERE id = ?", String.class, id))
			.isEqualTo("bruno");
	}

}
