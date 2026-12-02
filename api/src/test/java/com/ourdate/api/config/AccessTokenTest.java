package com.ourdate.api.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import javax.crypto.SecretKey;

import com.ourdate.api.auth.AccessTokenIssuer;
import com.ourdate.api.auth.AccessTokenIssuer.AccessToken;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

/** The API's own tokens: what {@link AccessTokenIssuer} signs, {@link SecurityConfig} accepts. */
class AccessTokenTest {

	static final String SECRET = "test-secret-that-is-at-least-32-bytes-long";

	static final UUID USER_ID = UUID.fromString("8f6b2c4e-0d1a-4c55-9a6e-2b1f3c4d5e6f");

	static final AuthProperties PROPERTIES = new AuthProperties(SECRET, "ourdate-api", Duration.ofDays(30));

	final SecurityConfig config = new SecurityConfig();

	final SecretKey key = SecurityConfig.accessTokenKey(SECRET);

	final JwtDecoder decoder = config.jwtDecoder(key, PROPERTIES);

	AccessToken issue(AuthProperties properties, SecretKey signingKey, Instant now) {
		return new AccessTokenIssuer(config.jwtEncoder(signingKey), properties, Clock.fixed(now, ZoneOffset.UTC))
			.issue(USER_ID, "ana@example.com");
	}

	AccessToken issue() {
		return issue(PROPERTIES, key, Instant.now());
	}

	@Test
	void acceptsItsOwnToken() {
		AccessToken token = issue();

		Jwt jwt = decoder.decode(token.value());

		assertThat(jwt.getSubject()).isEqualTo(USER_ID.toString());
		assertThat(jwt.getClaimAsString("email")).isEqualTo("ana@example.com");
		assertThat(jwt.getExpiresAt()).isEqualTo(token.expiresAt().truncatedTo(ChronoUnit.SECONDS));
		assertThat(token.expiresAt()).isAfter(Instant.now().plus(Duration.ofDays(29)));
	}

	@Test
	void rejectsATokenSignedWithAnotherKey() {
		SecretKey other = SecurityConfig.accessTokenKey("another-secret-that-is-32-bytes-long!!");
		AccessToken token = issue(PROPERTIES, other, Instant.now());

		assertThatThrownBy(() -> decoder.decode(token.value())).isInstanceOf(JwtException.class);
	}

	@Test
	void rejectsATamperedToken() {
		String[] parts = issue().value().split("\\.");
		String forged = parts[0] + "." + parts[1] + "x." + parts[2];

		assertThatThrownBy(() -> decoder.decode(forged)).isInstanceOf(JwtException.class);
	}

	@Test
	void rejectsAnExpiredToken() {
		AccessToken token = issue(PROPERTIES, key, Instant.now().minus(Duration.ofDays(31)));

		assertThatThrownBy(() -> decoder.decode(token.value())).isInstanceOf(BadJwtException.class);
	}

	@Test
	void rejectsAnotherIssuer() {
		AuthProperties other = new AuthProperties(SECRET, "someone-else", Duration.ofDays(30));
		AccessToken token = issue(other, key, Instant.now());

		assertThatThrownBy(() -> decoder.decode(token.value())).isInstanceOf(BadJwtException.class);
	}

	@Test
	void requiresALongEnoughSecret() {
		assertThatThrownBy(() -> SecurityConfig.accessTokenKey("too-short"))
			.isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("32 bytes");
	}

	@Test
	void generatesARandomKeyWhenTheSecretIsBlank() {
		assertThat(SecurityConfig.accessTokenKey("").getEncoded()).hasSize(32)
			.isNotEqualTo(SecurityConfig.accessTokenKey("").getEncoded());
	}

}
