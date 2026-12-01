package com.ourdate.api.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;

class JwtValidatorTest {

	static final String ISSUER = "https://abc.supabase.co/auth/v1";

	final OAuth2TokenValidator<Jwt> validator = SecurityConfig
		.jwtValidator(new AuthProperties("unused", ISSUER, "authenticated"));

	static Jwt token(Consumer<Jwt.Builder> customizer) {
		Jwt.Builder builder = Jwt.withTokenValue("t")
			.header("alg", "ES256")
			.subject("8f6b2c4e-0d1a-4c55-9a6e-2b1f3c4d5e6f")
			.issuer(ISSUER)
			.audience(List.of("authenticated"))
			.issuedAt(Instant.now().minusSeconds(60))
			.expiresAt(Instant.now().plusSeconds(3600));
		customizer.accept(builder);
		return builder.build();
	}

	@Test
	void acceptsSupabaseAccessToken() {
		assertThat(validator.validate(token(b -> {
		})).hasErrors()).isFalse();
	}

	@Test
	void rejectsWrongIssuer() {
		assertThat(validator.validate(token(b -> b.issuer("https://evil.example.com/auth/v1"))).hasErrors()).isTrue();
	}

	@Test
	void rejectsWrongAudience() {
		assertThat(validator.validate(token(b -> b.audience(List.of("anon")))).hasErrors()).isTrue();
	}

	@Test
	void rejectsNonUuidSubject() {
		assertThat(validator.validate(token(b -> b.subject("not-a-uuid"))).hasErrors()).isTrue();
	}

	@Test
	void rejectsExpiredToken() {
		assertThat(validator.validate(token(b -> b.issuedAt(Instant.now().minusSeconds(7200))
			.expiresAt(Instant.now().minusSeconds(3600)))).hasErrors()).isTrue();
	}

	@Test
	void skipsIssuerAndAudienceChecksWhenBlank() {
		OAuth2TokenValidator<Jwt> lenient = SecurityConfig.jwtValidator(new AuthProperties("unused", "", ""));
		assertThat(lenient.validate(token(b -> b.issuer("https://other.example.com").audience(List.of("x"))))
			.hasErrors()).isFalse();
	}

}
