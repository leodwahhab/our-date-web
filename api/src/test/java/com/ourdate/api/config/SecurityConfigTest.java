package com.ourdate.api.config;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ourdate.api.user.ActiveUserCheck;
import com.ourdate.api.user.ActiveUserCheck.AccountGoneException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@WebMvcTest(controllers = SecurityConfigTest.ProbeController.class)
@Import({ SecurityConfig.class, CorsConfig.class, SecurityConfigTest.ProbeController.class })
@TestPropertySource(properties = "ourdate.cors.allowed-origins=https://app.example.com,http://localhost:3000")
class SecurityConfigTest {

	static final String USER_ID = "8f6b2c4e-0d1a-4c55-9a6e-2b1f3c4d5e6f";

	@RestController
	static class ProbeController {

		@GetMapping({ "/api/probe", "/api/auth/login" })
		String probe() {
			return "ok";
		}

		@PostMapping({ "/api/auth/login", "/api/auth/signup" })
		String publicPost() {
			return "ok";
		}

	}

	@Autowired
	MockMvc mvc;

	@MockitoBean
	JwtDecoder jwtDecoder;

	@MockitoBean
	ActiveUserCheck activeUserCheck;

	@Test
	void rejectsRequestWithoutToken() throws Exception {
		mvc.perform(get("/api/probe")).andExpect(status().isUnauthorized());
		verify(activeUserCheck, never()).requireActive(any());
	}

	@Test
	void rejectsInvalidBearerToken() throws Exception {
		given(jwtDecoder.decode("bad")).willThrow(new BadJwtException("bad"));
		mvc.perform(get("/api/probe").header("Authorization", "Bearer bad")).andExpect(status().isUnauthorized());
		verify(activeUserCheck, never()).requireActive(any());
	}

	@Test
	void acceptsRequestWithJwt() throws Exception {
		mvc.perform(get("/api/probe").with(jwt())).andExpect(status().isOk());
	}

	@Test
	void checksTheAccountOnAuthenticatedRequests() throws Exception {
		mvc.perform(get("/api/probe").with(jwt().jwt(j -> j.subject(USER_ID)))).andExpect(status().isOk());
		verify(activeUserCheck).requireActive(argThat(token -> USER_ID.equals(token.getSubject())));
	}

	@Test
	void rejectsATokenOfADeletedAccount() throws Exception {
		willThrow(new AccountGoneException()).given(activeUserCheck).requireActive(any());

		mvc.perform(get("/api/probe").with(jwt().jwt(j -> j.subject(USER_ID))))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.code").value("account_not_found"));
	}

	@Test
	void signUpAndSignInArePublic() throws Exception {
		mvc.perform(post("/api/auth/login")).andExpect(status().isOk());
		mvc.perform(post("/api/auth/signup")).andExpect(status().isOk());
		mvc.perform(get("/api/auth/login")).andExpect(status().isUnauthorized());
	}

	@Test
	void allowsPreflightFromConfiguredOrigin() throws Exception {
		mvc.perform(options("/api/probe")
				.header("Origin", "https://app.example.com")
				.header("Access-Control-Request-Method", "GET")
				.header("Access-Control-Request-Headers", "authorization"))
			.andExpect(status().isOk())
			.andExpect(header().string("Access-Control-Allow-Origin", "https://app.example.com"));
		verify(activeUserCheck, never()).requireActive(any());
	}

	@Test
	void rejectsPreflightFromUnknownOrigin() throws Exception {
		mvc.perform(options("/api/probe")
				.header("Origin", "https://evil.example.com")
				.header("Access-Control-Request-Method", "GET"))
			.andExpect(status().isForbidden());
	}

}
