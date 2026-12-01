package com.ourdate.api.config;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@WebMvcTest(controllers = SecurityConfigTest.ProbeController.class)
@Import({ SecurityConfig.class, CorsConfig.class, SecurityConfigTest.ProbeController.class })
@TestPropertySource(properties = "ourdate.cors.allowed-origins=https://app.example.com,http://localhost:3000")
class SecurityConfigTest {

	@RestController
	static class ProbeController {

		@GetMapping("/api/probe")
		String probe() {
			return "ok";
		}

	}

	@Autowired
	MockMvc mvc;

	@MockitoBean
	JwtDecoder jwtDecoder;

	@Test
	void rejectsRequestWithoutToken() throws Exception {
		mvc.perform(get("/api/probe")).andExpect(status().isUnauthorized());
	}

	@Test
	void acceptsRequestWithJwt() throws Exception {
		mvc.perform(get("/api/probe").with(jwt())).andExpect(status().isOk());
	}

	@Test
	void allowsPreflightFromConfiguredOrigin() throws Exception {
		mvc.perform(options("/api/probe")
				.header("Origin", "https://app.example.com")
				.header("Access-Control-Request-Method", "GET")
				.header("Access-Control-Request-Headers", "authorization"))
			.andExpect(status().isOk())
			.andExpect(header().string("Access-Control-Allow-Origin", "https://app.example.com"));
	}

	@Test
	void rejectsPreflightFromUnknownOrigin() throws Exception {
		mvc.perform(options("/api/probe")
				.header("Origin", "https://evil.example.com")
				.header("Access-Control-Request-Method", "GET"))
			.andExpect(status().isForbidden());
	}

}
