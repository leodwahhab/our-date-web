package com.ourdate.api.auth;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import com.ourdate.api.config.AuthProperties;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

/** Signs the API's access tokens. {@code SecurityConfig}'s decoder checks them. */
@Component
public class AccessTokenIssuer {

	public record AccessToken(String value, Instant expiresAt) {
	}

	private final JwtEncoder encoder;

	private final AuthProperties properties;

	private final Clock clock;

	public AccessTokenIssuer(JwtEncoder encoder, AuthProperties properties, Clock clock) {
		this.encoder = encoder;
		this.properties = properties;
		this.clock = clock;
	}

	public AccessToken issue(UUID userId, String email) {
		Instant now = this.clock.instant();
		Instant expiresAt = now.plus(this.properties.tokenTtl());
		JwtClaimsSet claims = JwtClaimsSet.builder()
			.issuer(this.properties.issuer())
			.subject(userId.toString())
			.claim("email", email)
			.issuedAt(now)
			.expiresAt(expiresAt)
			.build();
		JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
		String value = this.encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
		return new AccessToken(value, expiresAt);
	}

}
