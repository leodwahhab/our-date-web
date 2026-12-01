package com.ourdate.api.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import com.ourdate.api.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.junit.jupiter.Testcontainers;

@Import({ TestcontainersConfiguration.class, AccountDeletionIntegrationTest.ListenerConfig.class })
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class AccountDeletionIntegrationTest {

	/** Stands in for the couples feature: records calls and checks the user still exists. */
	static class RecordingListener implements UserDeletionListener {

		final JdbcTemplate jdbc;

		final List<UUID> calls = new CopyOnWriteArrayList<>();

		final Map<UUID, Integer> rowsSeen = new ConcurrentHashMap<>();

		final Set<UUID> failFor = ConcurrentHashMap.newKeySet();

		RecordingListener(JdbcTemplate jdbc) {
			this.jdbc = jdbc;
		}

		@Override
		public void beforeUserDeleted(UUID userId) {
			calls.add(userId);
			rowsSeen.put(userId,
					jdbc.queryForObject("SELECT count(*) FROM app_user WHERE id = ?", Integer.class, userId));
			if (failFor.contains(userId)) {
				throw new IllegalStateException("cannot leave the couple");
			}
		}

	}

	@TestConfiguration(proxyBeanMethods = false)
	static class ListenerConfig {

		@Bean
		RecordingListener recordingListener(JdbcTemplate jdbc) {
			return new RecordingListener(jdbc);
		}

	}

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	RecordingListener listener;

	@Autowired
	AccountDeletionService accountDeletion;

	static RequestPostProcessor user(UUID id) {
		return jwt().jwt(j -> j.subject(id.toString())
			.claim("email", "ana@example.com")
			.claim("user_metadata", Map.of("full_name", "Ana Lima")));
	}

	int rowCount(UUID id) {
		return jdbc.queryForObject("SELECT count(*) FROM app_user WHERE id = ?", Integer.class, id);
	}

	@Test
	void deletesPersonalDataAfterTheListenersRan() throws Exception {
		UUID id = UUID.randomUUID();
		UUID other = UUID.randomUUID();
		mvc.perform(get("/api/me").with(user(id))).andExpect(status().isOk());
		mvc.perform(get("/api/me").with(user(other))).andExpect(status().isOk());

		// No service role key in tests: the Supabase auth deletion is skipped with a warning.
		mvc.perform(delete("/api/me").with(user(id))).andExpect(status().isNoContent());

		assertThat(listener.calls).containsOnlyOnce(id);
		assertThat(listener.rowsSeen.get(id)).as("listener runs before the row is deleted").isEqualTo(1);
		assertThat(rowCount(id)).isZero();
		assertThat(rowCount(other)).as("other users are untouched").isEqualTo(1);
	}

	@Test
	void aFailingListenerKeepsEverything() throws Exception {
		UUID id = UUID.randomUUID();
		mvc.perform(get("/api/me").with(user(id))).andExpect(status().isOk());
		listener.failFor.add(id);

		assertThatThrownBy(() -> accountDeletion.deleteAccount(id)).isInstanceOf(IllegalStateException.class);

		assertThat(rowCount(id)).isEqualTo(1);
	}

}
