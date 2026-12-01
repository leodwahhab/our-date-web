package com.ourdate.api.user;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Deletes Supabase auth users through the Admin API
 * ({@code DELETE /auth/v1/admin/users/{id}}). Optional: without a service role key it logs a
 * warning and does nothing, and the auth account must be removed in the Supabase dashboard.
 */
@Component
@EnableConfigurationProperties(SupabaseAdminProperties.class)
public class SupabaseAdminClient {

	private static final Logger log = LoggerFactory.getLogger(SupabaseAdminClient.class);

	private static final Duration TIMEOUT = Duration.ofSeconds(10);

	private final RestClient rest;

	@Autowired
	public SupabaseAdminClient(SupabaseAdminProperties properties) {
		this(properties, RestClient.builder().requestFactory(timeoutRequestFactory()));
	}

	SupabaseAdminClient(SupabaseAdminProperties properties, RestClient.Builder builder) {
		this.rest = properties.configured() ? builder.baseUrl(properties.url())
			.defaultHeaders(headers -> authenticate(headers, properties.serviceRoleKey()))
			.build() : null;
	}

	public boolean isConfigured() {
		return this.rest != null;
	}

	/**
	 * Deletes the auth user. An already-deleted user counts as success.
	 * @throws AuthUserDeletionException if Supabase could not be reached or refused
	 */
	public void deleteAuthUser(UUID userId) {
		if (this.rest == null) {
			log.warn("SUPABASE_SERVICE_ROLE_KEY is not set: skipped deleting Supabase auth user {}. "
					+ "Delete it in the Supabase dashboard (Authentication > Users).", userId);
			return;
		}
		try {
			this.rest.delete().uri("/auth/v1/admin/users/{id}", userId).retrieve().toBodilessEntity();
		}
		catch (HttpClientErrorException.NotFound ex) {
			log.info("Supabase auth user {} was already deleted", userId);
		}
		catch (RestClientException ex) {
			throw new AuthUserDeletionException(userId, ex);
		}
	}

	private static void authenticate(HttpHeaders headers, String key) {
		headers.set("apikey", key);
		// Legacy service_role keys are JWTs and also go in Authorization. New secret keys
		// (sb_secret_...) must only be sent as apikey.
		if (key.startsWith("eyJ")) {
			headers.setBearerAuth(key);
		}
	}

	private static JdkClientHttpRequestFactory timeoutRequestFactory() {
		JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
				HttpClient.newBuilder().connectTimeout(TIMEOUT).build());
		factory.setReadTimeout(TIMEOUT);
		return factory;
	}

	/** The Supabase auth account could not be deleted. */
	public static class AuthUserDeletionException extends RuntimeException {

		AuthUserDeletionException(UUID userId, Throwable cause) {
			super("Could not delete Supabase auth user " + userId, cause);
		}

	}

}
