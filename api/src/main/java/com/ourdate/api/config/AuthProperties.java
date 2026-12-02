package com.ourdate.api.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * How the API signs and checks its own access tokens. Bound from {@code ourdate.auth}.
 *
 * @param jwtSecret HMAC key for HS256, at least 32 bytes. Blank: a random key per process (local
 * dev only; every restart signs everyone out)
 * @param issuer the {@code iss} claim the API writes and requires
 * @param tokenTtl how long an access token is valid. There are no refresh tokens: when it
 * expires, the user signs in again
 */
@ConfigurationProperties(prefix = "ourdate.auth")
public record AuthProperties(String jwtSecret, String issuer, Duration tokenTtl) {

}
