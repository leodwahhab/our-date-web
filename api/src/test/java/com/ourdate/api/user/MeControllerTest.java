package com.ourdate.api.user;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.UUID;

import com.ourdate.api.config.CorsConfig;
import com.ourdate.api.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest(controllers = MeController.class)
@Import({ SecurityConfig.class, CorsConfig.class })
class MeControllerTest {

	static final UUID USER_ID = UUID.fromString("8f6b2c4e-0d1a-4c55-9a6e-2b1f3c4d5e6f");

	static final Instant CREATED_AT = Instant.parse("2026-12-01T10:00:00Z");

	@Autowired
	MockMvc mvc;

	@MockitoBean
	JwtDecoder jwtDecoder;

	@MockitoBean
	UserProvisioner userProvisioner;

	@MockitoBean
	UserService userService;

	@MockitoBean
	AccountDeletionService accountDeletionService;

	static RequestPostProcessor signedIn() {
		return jwt().jwt(j -> j.subject(USER_ID.toString()).claim("email", "ana@example.com"));
	}

	@Test
	void getMeRequiresAToken() throws Exception {
		mvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
		verify(userProvisioner, never()).ensureProvisioned(any());
	}

	@Test
	void getMeProvisionsAndReturnsTheProfile() throws Exception {
		given(userService.get(USER_ID))
			.willReturn(new AppUser(USER_ID, "Ana Lima", "https://lh3.googleusercontent.com/a/x", CREATED_AT));

		mvc.perform(get("/api/me").with(signedIn()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.id").value(USER_ID.toString()))
			.andExpect(jsonPath("$.displayName").value("Ana Lima"))
			.andExpect(jsonPath("$.avatarUrl").value("https://lh3.googleusercontent.com/a/x"))
			.andExpect(jsonPath("$.email").value("ana@example.com"));

		verify(userProvisioner).ensureProvisioned(any());
	}

	@Test
	void patchMeUpdatesTheDisplayName() throws Exception {
		given(userService.updateDisplayName(USER_ID, "  Ana  "))
			.willReturn(new AppUser(USER_ID, "Ana", null, CREATED_AT));

		mvc.perform(patch("/api/me").with(signedIn())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"displayName\":\"  Ana  \"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.displayName").value("Ana"));
	}

	@Test
	void patchMeRejectsABlankName() throws Exception {
		mvc.perform(patch("/api/me").with(signedIn()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"displayName\":\"   \"}"))
			.andExpect(status().isBadRequest());
	}

	@Test
	void deleteMeRequiresAToken() throws Exception {
		mvc.perform(delete("/api/me")).andExpect(status().isUnauthorized());
		verify(accountDeletionService, never()).deleteAccount(any());
	}

	@Test
	void deleteMeDeletesTheCallersAccount() throws Exception {
		mvc.perform(delete("/api/me").with(signedIn())).andExpect(status().isNoContent());
		verify(accountDeletionService).deleteAccount(USER_ID);
	}

	@Test
	void deleteMeReportsAFailedAuthAccountDeletion() throws Exception {
		willThrow(new SupabaseAdminClient.AuthUserDeletionException(USER_ID, new RuntimeException("down")))
			.given(accountDeletionService).deleteAccount(USER_ID);

		mvc.perform(delete("/api/me").with(signedIn()))
			.andExpect(status().isBadGateway())
			.andExpect(jsonPath("$.detail").exists());
	}

	@Test
	void patchMeRejectsATooLongName() throws Exception {
		mvc.perform(patch("/api/me").with(signedIn()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"displayName\":\"" + "a".repeat(81) + "\"}"))
			.andExpect(status().isBadRequest());
	}

}
