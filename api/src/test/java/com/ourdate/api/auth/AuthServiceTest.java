package com.ourdate.api.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import com.ourdate.api.auth.AccessTokenIssuer.AccessToken;
import com.ourdate.api.error.ApiException;
import com.ourdate.api.user.AppUserRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;

class AuthServiceTest {

	static final AccessToken TOKEN = new AccessToken("token", Instant.parse("2027-01-01T00:00:00Z"));

	AppUserRepository users = mock();

	UserCredentialRepository credentials = mock();

	PasswordEncoder passwordEncoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();

	AccessTokenIssuer tokens = mock();

	LoginThrottle throttle = new LoginThrottle();

	AuthService service = new AuthService(users, credentials, passwordEncoder, tokens, throttle,
			mock(PlatformTransactionManager.class));

	static UserCredential credential(UUID id, String email, String hash) {
		UserCredential credential = BeanUtils.instantiateClass(UserCredential.class);
		ReflectionTestUtils.setField(credential, "userId", id);
		ReflectionTestUtils.setField(credential, "email", email);
		ReflectionTestUtils.setField(credential, "passwordHash", hash);
		return credential;
	}

	static void assertCode(Throwable thrown, HttpStatus status, String code) {
		assertThat(thrown).isInstanceOf(ApiException.class);
		assertThat(((ApiException) thrown).status()).isEqualTo(status);
		assertThat(((ApiException) thrown).code()).isEqualTo(code);
	}

	@Test
	void signUpStoresAHashNotThePassword() {
		given(tokens.issue(any(), eq("ana@example.com"))).willReturn(TOKEN);

		assertThat(service.signUp("  Ana@Example.com ", "correct horse", null)).isEqualTo(TOKEN);

		ArgumentCaptor<UUID> id = ArgumentCaptor.forClass(UUID.class);
		ArgumentCaptor<String> hash = ArgumentCaptor.forClass(String.class);
		verify(users).insertIfAbsent(id.capture(), eq("ana"), eq(null));
		verify(credentials).insert(eq(id.getValue()), eq("ana@example.com"), hash.capture());
		assertThat(hash.getValue()).startsWith("{bcrypt}").doesNotContain("correct horse");
		assertThat(passwordEncoder.matches("correct horse", hash.getValue())).isTrue();
		verify(tokens).issue(id.getValue(), "ana@example.com");
	}

	@Test
	void signUpUsesTheChosenDisplayName() {
		service.signUp("ana@example.com", "correct horse", "  Ana Lima ");

		verify(users).insertIfAbsent(any(), eq("Ana Lima"), eq(null));
	}

	@Test
	void signUpWithATakenEmailFails() {
		willThrow(new DataIntegrityViolationException("duplicate")).given(credentials)
			.insert(any(), anyString(), anyString());

		Throwable thrown = catchThrowable(
				() -> service.signUp("ana@example.com", "correct horse", null));

		assertCode(thrown, HttpStatus.CONFLICT, AuthErrors.EMAIL_TAKEN);
		verify(tokens, never()).issue(any(), any());
	}

	@Test
	void signUpRejectsPasswordsBCryptWouldTruncate() {
		String longPassword = "é".repeat(40); // 40 chars, 80 bytes

		Throwable thrown = catchThrowable(
				() -> service.signUp("ana@example.com", longPassword, null));

		assertCode(thrown, HttpStatus.BAD_REQUEST, AuthErrors.PASSWORD_TOO_LONG);
	}

	@Test
	void signInWithTheRightPassword() {
		UUID id = UUID.randomUUID();
		given(credentials.findByEmail("ana@example.com"))
			.willReturn(Optional.of(credential(id, "ana@example.com", passwordEncoder.encode("correct horse"))));
		given(tokens.issue(id, "ana@example.com")).willReturn(TOKEN);

		assertThat(service.signIn("ANA@example.com", "correct horse")).isEqualTo(TOKEN);
	}

	@Test
	void signInWithAWrongPasswordOrUnknownEmailFailsTheSameWay() {
		given(credentials.findByEmail("ana@example.com")).willReturn(Optional
			.of(credential(UUID.randomUUID(), "ana@example.com", passwordEncoder.encode("correct horse"))));

		Throwable wrongPassword = catchThrowable(() -> service.signIn("ana@example.com", "wrong"));
		Throwable unknownEmail = catchThrowable(() -> service.signIn("nobody@example.com", "correct horse"));

		assertCode(wrongPassword, HttpStatus.UNAUTHORIZED, AuthErrors.INVALID_CREDENTIALS);
		assertCode(unknownEmail, HttpStatus.UNAUTHORIZED, AuthErrors.INVALID_CREDENTIALS);
		assertThat(wrongPassword).hasMessage(unknownEmail.getMessage());
		verify(tokens, never()).issue(any(), any());
	}

	@Test
	void tooManyFailuresLockTheEmailEvenForTheRightPassword() {
		given(credentials.findByEmail("ana@example.com")).willReturn(Optional
			.of(credential(UUID.randomUUID(), "ana@example.com", passwordEncoder.encode("correct horse"))));
		for (int i = 0; i < LoginThrottle.MAX_FAILURES; i++) {
			assertThatThrownBy(() -> service.signIn("ana@example.com", "wrong")).isInstanceOf(ApiException.class);
		}

		Throwable thrown = catchThrowable(() -> service.signIn("ana@example.com", "correct horse"));

		assertCode(thrown, HttpStatus.TOO_MANY_REQUESTS, AuthErrors.TOO_MANY_ATTEMPTS);
	}

	@Test
	void displayNameFallsBackToTheEmail() {
		assertThat(AuthService.displayName(null, "ana.lima@example.com")).isEqualTo("ana.lima");
		assertThat(AuthService.displayName("   ", "ana@example.com")).isEqualTo("ana");
		assertThat(AuthService.displayName(null, "@example.com")).isEqualTo(AuthService.FALLBACK_NAME);
	}

}
