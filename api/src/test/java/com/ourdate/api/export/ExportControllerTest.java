package com.ourdate.api.export;

import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.ourdate.api.config.CorsConfig;
import com.ourdate.api.config.SecurityConfig;
import com.ourdate.api.user.ActiveUserCheck;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = ExportController.class)
@Import({ SecurityConfig.class, CorsConfig.class })
class ExportControllerTest {

	static final UUID USER = UUID.fromString("8f6b2c4e-0d1a-4c55-9a6e-2b1f3c4d5e6f");

	@Autowired
	MockMvc mvc;

	@MockitoBean
	JwtDecoder jwtDecoder;

	@MockitoBean
	ActiveUserCheck activeUserCheck;

	@MockitoBean
	ExportService exportService;

	@Test
	void requiresAToken() throws Exception {
		mvc.perform(get("/api/me/export")).andExpect(status().isUnauthorized());
	}

	@Test
	void returnsTheCallersExportAsAnAttachment() throws Exception {
		Map<String, Object> sections = new LinkedHashMap<>();
		sections.put("profile", Map.of("displayName", "Ana"));
		given(exportService.export(USER)).willReturn(
				new ExportService.DataExport("ourdate-export/1", Instant.parse("2026-12-01T12:00:00Z"), sections));

		mvc.perform(get("/api/me/export").with(jwt().jwt(j -> j.subject(USER.toString()))))
			.andExpect(status().isOk())
			.andExpect(header().string("Content-Disposition", "attachment; filename=\"ourdate-export-2026-12-01.json\""))
			.andExpect(jsonPath("$.format").value("ourdate-export/1"))
			.andExpect(jsonPath("$.sections.profile.displayName").value("Ana"));
	}

}
