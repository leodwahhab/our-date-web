package com.ourdate.api.user;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

class JwtProfileTest {

	static Jwt token(Consumer<Jwt.Builder> customizer) {
		Jwt.Builder builder = Jwt.withTokenValue("t").header("alg", "ES256").subject("8f6b2c4e-0d1a-4c55-9a6e-2b1f3c4d5e6f");
		customizer.accept(builder);
		return builder.build();
	}

	@Test
	void usesGoogleNameAndPhoto() {
		JwtProfile profile = JwtProfile.from(token(b -> b.claim("email", "ana@example.com")
			.claim("user_metadata", Map.of("full_name", "Ana Lima", "name", "Ana", "avatar_url",
					"https://lh3.googleusercontent.com/a/x", "picture", "https://other"))));

		assertThat(profile).isEqualTo(new JwtProfile("Ana Lima", "https://lh3.googleusercontent.com/a/x"));
	}

	@Test
	void fallsBackToNameAndPicture() {
		JwtProfile profile = JwtProfile.from(token(
				b -> b.claim("user_metadata", Map.of("name", " Ana ", "picture", "https://lh3.googleusercontent.com/p"))));

		assertThat(profile).isEqualTo(new JwtProfile("Ana", "https://lh3.googleusercontent.com/p"));
	}

	@Test
	void fallsBackToTheEmailLocalPartForMagicLinkUsers() {
		JwtProfile profile = JwtProfile.from(token(b -> b.claim("email", "bruno.souza@example.com")
			.claim("user_metadata", Map.of("email", "bruno.souza@example.com"))));

		assertThat(profile).isEqualTo(new JwtProfile("bruno.souza", null));
	}

	@Test
	void usesAPlaceholderWithoutNameOrEmail() {
		assertThat(JwtProfile.from(token(b -> {
		})).displayName()).isEqualTo(JwtProfile.FALLBACK_NAME);
	}

	@Test
	void ignoresNonHttpAvatarsAndTruncatesLongNames() {
		JwtProfile profile = JwtProfile.from(token(b -> b.claim("user_metadata",
				Map.of("full_name", "x".repeat(200), "avatar_url", "javascript:alert(1)"))));

		assertThat(profile.displayName()).hasSize(AppUser.DISPLAY_NAME_MAX_LENGTH);
		assertThat(profile.avatarUrl()).isNull();
	}

}
