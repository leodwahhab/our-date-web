package com.ourdate.api.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * How the API validates Supabase access tokens. Bound from {@code ourdate.auth}.
 *
 * @param jwkSetUri Supabase JWKS endpoint, {@code <SUPABASE_URL>/auth/v1/.well-known/jwks.json}
 * @param issuer expected {@code iss} claim, {@code <SUPABASE_URL>/auth/v1}; blank skips the check
 * @param audience expected {@code aud} claim ({@code authenticated} for signed-in users); blank
 * skips the check
 */
@ConfigurationProperties(prefix = "ourdate.auth")
public record AuthProperties(String jwkSetUri, String issuer, String audience) {

}
