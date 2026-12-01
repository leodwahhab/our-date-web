package com.ourdate.api.config;

import static org.springframework.security.config.Customizer.withDefaults;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.ourdate.api.user.UserProvisioner;
import com.ourdate.api.user.UserProvisioningFilter;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.util.StringUtils;

/**
 * Stateless JWT resource server. Public: health check, OpenAPI docs and the paths in
 * {@link #PUBLIC_PATHS}. Everything else needs a valid Supabase access token, and the caller's
 * {@code app_user} row is provisioned on the first authenticated request
 * ({@link UserProvisioningFilter}).
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AuthProperties.class)
public class SecurityConfig {

	static final String[] PUBLIC_PATHS = {
			"/actuator/health",
			"/actuator/health/**",
			"/v3/api-docs",
			"/v3/api-docs/**",
			"/swagger-ui.html",
			"/swagger-ui/**",
			"/error",
	};

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, UserProvisioner userProvisioner) throws Exception {
		http
			.cors(withDefaults())
			.csrf(csrf -> csrf.disable())
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.authorizeHttpRequests(auth -> auth
				.requestMatchers(PUBLIC_PATHS).permitAll()
				.anyRequest().authenticated())
			.oauth2ResourceServer(oauth2 -> oauth2.jwt(withDefaults()))
			.addFilterAfter(new UserProvisioningFilter(userProvisioner), BearerTokenAuthenticationFilter.class);
		return http.build();
	}

	/**
	 * Supabase signs access tokens with asymmetric keys published at its JWKS endpoint (ES256 by
	 * default, RS256 for older projects). Keys are fetched lazily, on the first token.
	 */
	@Bean
	JwtDecoder jwtDecoder(AuthProperties properties) {
		NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(properties.jwkSetUri())
			.jwsAlgorithm(SignatureAlgorithm.ES256)
			.jwsAlgorithm(SignatureAlgorithm.RS256)
			.build();
		decoder.setJwtValidator(jwtValidator(properties));
		return decoder;
	}

	static OAuth2TokenValidator<Jwt> jwtValidator(AuthProperties properties) {
		List<OAuth2TokenValidator<Jwt>> validators = new ArrayList<>();
		validators.add(new JwtTimestampValidator());
		if (StringUtils.hasText(properties.issuer())) {
			validators.add(new JwtIssuerValidator(properties.issuer()));
		}
		if (StringUtils.hasText(properties.audience())) {
			String audience = properties.audience();
			validators.add(jwt -> jwt.getAudience() != null && jwt.getAudience().contains(audience)
					? OAuth2TokenValidatorResult.success()
					: invalid("The aud claim must contain " + audience));
		}
		// Our user ids are Supabase auth user ids (uuid).
		validators.add(jwt -> isUuid(jwt.getSubject()) ? OAuth2TokenValidatorResult.success()
				: invalid("The sub claim must be a uuid"));
		return new DelegatingOAuth2TokenValidator<>(validators);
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
