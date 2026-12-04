package com.ourdate.api.config;

import static org.springframework.security.config.Customizer.withDefaults;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.List;
import java.util.UUID;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.ourdate.api.user.ActiveUserCheck;
import com.ourdate.api.user.ActiveUserFilter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.util.StringUtils;

/**
 * Stateless JWT resource server. The API issues its own access tokens (HS256, see
 * {@code com.ourdate.api.auth}); there is no external identity provider. Public: health check,
 * OpenAPI docs, sign-up and sign-in. Everything else needs a valid access token for an account
 * that still exists ({@link ActiveUserFilter}).
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AuthProperties.class)
public class SecurityConfig {

	private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);

	/** HS256 needs a key of at least 256 bits. */
	static final int MIN_SECRET_BYTES = 32;

	static final String[] PUBLIC_PATHS = {
			"/actuator/health",
			"/actuator/health/**",
			"/v3/api-docs",
			"/v3/api-docs/**",
			"/swagger-ui.html",
			"/swagger-ui/**",
			"/error",
	};

	static final String[] PUBLIC_POSTS = { "/api/auth/signup", "/api/auth/login" };

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, ActiveUserCheck activeUserCheck) throws Exception {
		http
			.cors(withDefaults())
			.csrf(csrf -> csrf.disable())
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.authorizeHttpRequests(auth -> auth
				.requestMatchers(PUBLIC_PATHS).permitAll()
				.requestMatchers(HttpMethod.POST, PUBLIC_POSTS).permitAll()
				.anyRequest().authenticated())
			.oauth2ResourceServer(oauth2 -> oauth2.jwt(withDefaults()))
			.addFilterAfter(new ActiveUserFilter(activeUserCheck), BearerTokenAuthenticationFilter.class);
		return http.build();
	}

	/** BCrypt, stored with an {@code {id}} prefix so the algorithm can be upgraded later. */
	@Bean
	PasswordEncoder passwordEncoder() {
		return PasswordEncoderFactories.createDelegatingPasswordEncoder();
	}

	@Bean
	SecretKey accessTokenKey(AuthProperties properties) {
		return accessTokenKey(properties.jwtSecret());
	}

	static SecretKey accessTokenKey(String secret) {
		byte[] bytes;
		if (StringUtils.hasText(secret)) {
			bytes = secret.getBytes(StandardCharsets.UTF_8);
			if (bytes.length < MIN_SECRET_BYTES) {
				throw new IllegalStateException(
						"AUTH_JWT_SECRET must be at least " + MIN_SECRET_BYTES + " bytes long");
			}
		}
		else {
			log.warn("AUTH_JWT_SECRET is not set: using a random key. Every restart signs everyone out. "
					+ "Set it in production.");
			bytes = new byte[MIN_SECRET_BYTES];
			new SecureRandom().nextBytes(bytes);
		}
		return new SecretKeySpec(bytes, "HmacSHA256");
	}

	@Bean
	JwtEncoder jwtEncoder(SecretKey accessTokenKey) {
		return new NimbusJwtEncoder(new ImmutableSecret<>(accessTokenKey));
	}

	@Bean
	JwtDecoder jwtDecoder(SecretKey accessTokenKey, AuthProperties properties) {
		NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(accessTokenKey)
			.macAlgorithm(MacAlgorithm.HS256)
			.build();
		decoder.setJwtValidator(jwtValidator(properties));
		return decoder;
	}

	static OAuth2TokenValidator<Jwt> jwtValidator(AuthProperties properties) {
		return new DelegatingOAuth2TokenValidator<>(List.of(
				new JwtTimestampValidator(),
				new JwtIssuerValidator(properties.issuer()),
				// Our user ids are app_user ids (uuid).
				jwt -> isUuid(jwt.getSubject()) ? OAuth2TokenValidatorResult.success()
						: invalid("The sub claim must be a uuid")));
	}

	private static OAuth2TokenValidatorResult invalid(String description) {
		return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", description, null));
	}

	private static boolean isUuid(String value) {
		if (value == null) {
			return false;
		}
		try {
			UUID.fromString(value);
			return true;
		}
		catch (IllegalArgumentException ex) {
			return false;
		}
	}

}
