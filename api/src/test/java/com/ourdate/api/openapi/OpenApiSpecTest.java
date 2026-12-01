package com.ourdate.api.openapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Boots the full app under the {@code openapi} profile (no database needed) and writes the
 * spec to {@code api/openapi.json}. Runs on every {@code ./mvnw verify}; CI fails if the
 * committed file differs. Regenerate alone with {@code ./mvnw test -Dtest=OpenApiSpecTest}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("openapi")
class OpenApiSpecTest {

	static final Path SPEC_FILE = Path.of("openapi.json");

	@Autowired
	MockMvc mvc;

	@Test
	void writesOpenApiSpec() throws Exception {
		String spec = mvc.perform(get("/v3/api-docs"))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString(StandardCharsets.UTF_8);

		String normalized = spec.replace("\r\n", "\n").strip() + "\n";
		Files.writeString(SPEC_FILE, normalized, StandardCharsets.UTF_8);

		assertThat(normalized).contains("\"/api/ping\"");
	}

	@Test
	void healthIsPublic() throws Exception {
		mvc.perform(get("/actuator/health")).andExpect(status().isOk());
	}

	@Test
	void pingIsPublic() throws Exception {
		mvc.perform(get("/api/ping")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ok"));
	}

}
