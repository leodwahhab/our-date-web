package com.ourdate.api.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.headerDoesNotExist;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class SupabaseAdminClientTest {

	static final UUID USER_ID = UUID.fromString("8f6b2c4e-0d1a-4c55-9a6e-2b1f3c4d5e6f");

	static final String URL = "https://abc.supabase.co/auth/v1/admin/users/" + USER_ID;

	RestClient.Builder builder = RestClient.builder();

	MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

	@Test
	void deletesTheAuthUserWithALegacyServiceRoleKey() {
		SupabaseAdminClient client = new SupabaseAdminClient(
				new SupabaseAdminProperties("https://abc.supabase.co", "eyJhbGciOi.service.role"), builder);
		server.expect(requestTo(URL))
			.andExpect(method(HttpMethod.DELETE))
			.andExpect(header("apikey", "eyJhbGciOi.service.role"))
			.andExpect(header("Authorization", "Bearer eyJhbGciOi.service.role"))
			.andRespond(withSuccess());

		client.deleteAuthUser(USER_ID);

		server.verify();
	}

	@Test
	void sendsNewSecretKeysOnlyAsApikey() {
		SupabaseAdminClient client = new SupabaseAdminClient(
				new SupabaseAdminProperties("https://abc.supabase.co", "sb_secret_abc"), builder);
		server.expect(requestTo(URL))
			.andExpect(header("apikey", "sb_secret_abc"))
			.andExpect(headerDoesNotExist("Authorization"))
			.andRespond(withSuccess());

		client.deleteAuthUser(USER_ID);

		server.verify();
	}

	@Test
	void treatsAnAlreadyDeletedUserAsSuccess() {
		SupabaseAdminClient client = new SupabaseAdminClient(
				new SupabaseAdminProperties("https://abc.supabase.co", "sb_secret_abc"), builder);
		server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.NOT_FOUND));

		assertThatNoException().isThrownBy(() -> client.deleteAuthUser(USER_ID));
	}

	@Test
	void reportsFailures() {
		SupabaseAdminClient client = new SupabaseAdminClient(
				new SupabaseAdminProperties("https://abc.supabase.co", "sb_secret_abc"), builder);
		server.expect(requestTo(URL)).andRespond(withServerError());

		assertThatThrownBy(() -> client.deleteAuthUser(USER_ID))
			.isInstanceOf(SupabaseAdminClient.AuthUserDeletionException.class);
	}

	@Test
	void skipsWithoutAServiceRoleKey() {
		SupabaseAdminClient client = new SupabaseAdminClient(
				new SupabaseAdminProperties("https://abc.supabase.co", ""), builder);

		assertThat(client.isConfigured()).isFalse();
		client.deleteAuthUser(USER_ID); // no request expected
		server.verify();
	}

}
