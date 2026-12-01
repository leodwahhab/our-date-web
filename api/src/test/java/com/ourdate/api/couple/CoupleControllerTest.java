package com.ourdate.api.couple;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import com.ourdate.api.config.CorsConfig;
import com.ourdate.api.config.SecurityConfig;
import com.ourdate.api.couple.CoupleRepository.Invite;
import com.ourdate.api.couple.CoupleRepository.Member;
import com.ourdate.api.couple.CoupleService.CoupleView;
import com.ourdate.api.couple.CoupleService.InvitePreview;
import com.ourdate.api.user.UserProvisioner;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest(controllers = CoupleController.class)
@Import({ SecurityConfig.class, CorsConfig.class, CoupleControllerTest.FixedClock.class })
class CoupleControllerTest {

	static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");

	static final UUID ANA = UUID.fromString("8f6b2c4e-0d1a-4c55-9a6e-2b1f3c4d5e6f");

	static final UUID BRUNO = UUID.fromString("00000000-0000-0000-0000-00000000000b");

	static final UUID COUPLE = UUID.fromString("00000000-0000-0000-0000-0000000000c1");

	@TestConfiguration(proxyBeanMethods = false)
	static class FixedClock {

		@Bean
		Clock clock() {
			return Clock.fixed(NOW, ZoneOffset.UTC);
		}

	}

	@Autowired
	MockMvc mvc;

	@MockitoBean
	JwtDecoder jwtDecoder;

	@MockitoBean
	UserProvisioner userProvisioner;

	@MockitoBean
	CoupleService coupleService;

	static RequestPostProcessor ana() {
		return jwt().jwt(j -> j.subject(ANA.toString()));
	}

	static CoupleView soloCouple(Instant inviteExpiresAt) {
		return new CoupleView(COUPLE, NOW, null, new Invite("K7M2QX9P", COUPLE, ANA, NOW, inviteExpiresAt));
	}

	@Test
	void requiresAToken() throws Exception {
		mvc.perform(get("/api/couple")).andExpect(status().isUnauthorized());
		mvc.perform(post("/api/couple")).andExpect(status().isUnauthorized());
		mvc.perform(post("/api/couple/join").contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"x\"}"))
			.andExpect(status().isUnauthorized());
		verify(coupleService, never()).create(any());
	}

	@Test
	void getMyCoupleShowsThePartner() throws Exception {
		given(coupleService.findMyCouple(ANA)).willReturn(Optional.of(new CoupleView(COUPLE, NOW,
				new Member(BRUNO, 2, NOW, "Bruno", "https://example.com/b.png"), null)));

		mvc.perform(get("/api/couple").with(ana()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.id").value(COUPLE.toString()))
			.andExpect(jsonPath("$.partner.id").value(BRUNO.toString()))
			.andExpect(jsonPath("$.partner.displayName").value("Bruno"))
			.andExpect(jsonPath("$.partner.avatarUrl").value("https://example.com/b.png"))
			.andExpect(jsonPath("$.invite").doesNotExist());
	}

	@Test
	void getMyCoupleWhenSoloIsAProblemWithACode() throws Exception {
		given(coupleService.findMyCouple(ANA)).willReturn(Optional.empty());

		mvc.perform(get("/api/couple").with(ana()))
			.andExpect(status().isNotFound())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.code").value("not_in_couple"))
			.andExpect(jsonPath("$.status").value(404));
	}

	@Test
	void createReturnsTheInvite() throws Exception {
		given(coupleService.create(ANA)).willReturn(soloCouple(NOW.plusSeconds(3600)));

		mvc.perform(post("/api/couple").with(ana()))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.partner").doesNotExist())
			.andExpect(jsonPath("$.invite.code").value("K7M2QX9P"))
			.andExpect(jsonPath("$.invite.expired").value(false));
	}

	@Test
	void anExpiredInviteIsFlagged() throws Exception {
		given(coupleService.findMyCouple(ANA)).willReturn(Optional.of(soloCouple(NOW)));

		mvc.perform(get("/api/couple").with(ana())).andExpect(jsonPath("$.invite.expired").value(true));
	}

	@Test
	void createWhenAlreadyInACoupleIsAConflict() throws Exception {
		given(coupleService.create(ANA)).willThrow(CoupleErrors.alreadyInCouple());

		mvc.perform(post("/api/couple").with(ana()))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("already_in_couple"))
			.andExpect(jsonPath("$.detail").value("Leave your current couple first."));
	}

	@Test
	void regenerateInvite() throws Exception {
		given(coupleService.regenerateInvite(ANA)).willReturn(soloCouple(NOW.plusSeconds(3600)));

		mvc.perform(post("/api/couple/invite").with(ana()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.invite.code").value("K7M2QX9P"));
	}

	@Test
	void previewInvite() throws Exception {
		given(coupleService.previewInvite(BRUNO, "K7M2QX9P"))
			.willReturn(new InvitePreview("K7M2QX9P", new Member(ANA, 1, NOW, "Ana", null), NOW.plusSeconds(60)));

		mvc.perform(get("/api/invites/K7M2QX9P").with(jwt().jwt(j -> j.subject(BRUNO.toString()))))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.inviter.displayName").value("Ana"))
			.andExpect(jsonPath("$.code").value("K7M2QX9P"));
	}

	@Test
	void joinPassesTheCode() throws Exception {
		given(coupleService.join(ANA, "k7m2-qx9p")).willReturn(soloCouple(NOW.plusSeconds(60)));

		mvc.perform(post("/api/couple/join").with(ana())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"code\":\"k7m2-qx9p\"}")).andExpect(status().isOk());
	}

	@Test
	void joinErrorsCarryTheirCode() throws Exception {
		given(coupleService.join(ANA, "OLDCODE2")).willThrow(CoupleErrors.inviteExpired());

		mvc.perform(post("/api/couple/join").with(ana())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"code\":\"OLDCODE2\"}"))
			.andExpect(status().isGone())
			.andExpect(jsonPath("$.code").value("invite_expired"));
	}

	@Test
	void leave() throws Exception {
		mvc.perform(post("/api/couple/leave")).andExpect(status().isUnauthorized());
		verify(coupleService, never()).leave(any());

		mvc.perform(post("/api/couple/leave").with(ana())).andExpect(status().isNoContent());
		verify(coupleService).leave(ANA);
	}

	@Test
	void leaveWhenSolo() throws Exception {
		willThrow(CoupleErrors.notInCouple()).given(coupleService).leave(ANA);

		mvc.perform(post("/api/couple/leave").with(ana()))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("not_in_couple"));
	}

	@Test
	void joinNeedsACode() throws Exception {
		mvc.perform(post("/api/couple/join").with(ana()).contentType(MediaType.APPLICATION_JSON).content("{}"))
			.andExpect(status().isBadRequest());
		mvc.perform(post("/api/couple/join").with(ana())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"code\":\"" + "A".repeat(33) + "\"}")).andExpect(status().isBadRequest());
	}

}
