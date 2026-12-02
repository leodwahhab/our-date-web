package com.ourdate.api.auth;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import com.ourdate.api.auth.AccessTokenIssuer.AccessToken;
import com.ourdate.api.user.AppUser;
import com.ourdate.api.user.AppUserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

/** Email + password accounts. Passwords are only ever stored as hashes. */
@Service
public class AuthService {

	public static final int PASSWORD_MIN_LENGTH = 8;

	/** BCrypt ignores (Spring Security rejects) anything past 72 bytes. */
	public static final int PASSWORD_MAX_BYTES = 72;

	static final String FALLBACK_NAME = "OurDate user";

	private final AppUserRepository users;

	private final UserCredentialRepository credentials;

	private final PasswordEncoder passwordEncoder;

	private final AccessTokenIssuer tokens;

	private final LoginThrottle throttle;

	private final TransactionTemplate transaction;

	/** Compared against when the email is unknown, so both cases take as long. */
	private final String dummyHash;

	public AuthService(AppUserRepository users, UserCredentialRepository credentials, PasswordEncoder passwordEncoder,
			AccessTokenIssuer tokens, LoginThrottle throttle, PlatformTransactionManager transactionManager) {
		this.users = users;
		this.credentials = credentials;
		this.passwordEncoder = passwordEncoder;
		this.tokens = tokens;
		this.throttle = throttle;
		this.transaction = new TransactionTemplate(transactionManager);
		this.dummyHash = passwordEncoder.encode("not-a-real-password");
	}

	/**
	 * Creates the user and their credential in one transaction, then signs them in.
	 * @param displayName optional; defaults to the part of the email before the {@code @}
	 */
	public AccessToken signUp(String rawEmail, String password, String displayName) {
		String email = normalizeEmail(rawEmail);
		requireHashable(password);
		String hash = this.passwordEncoder.encode(password);
		UUID id = UUID.randomUUID();
		try {
			this.transaction.executeWithoutResult(status -> {
				this.users.insertIfAbsent(id, displayName(displayName, email), null);
				this.credentials.insert(id, email, hash);
			});
		}
		catch (DataIntegrityViolationException ex) {
			throw AuthErrors.emailTaken();
		}
		return this.tokens.issue(id, email);
	}

	public AccessToken signIn(String rawEmail, String password) {
		String email = normalizeEmail(rawEmail);
		if (this.throttle.isLocked(email)) {
			throw AuthErrors.tooManyAttempts();
		}
		Optional<UserCredential> credential = this.credentials.findByEmail(email);
		boolean matches;
		if (credential.isPresent()) {
			matches = this.passwordEncoder.matches(password, credential.get().getPasswordHash());
		}
		else {
			this.passwordEncoder.matches(password, this.dummyHash);
			matches = false;
		}
		if (!matches) {
			this.throttle.recordFailure(email);
			throw AuthErrors.invalidCredentials();
		}
		this.throttle.recordSuccess(email);
		return this.tokens.issue(credential.get().getUserId(), email);
	}

	static String normalizeEmail(String email) {
		return email.strip().toLowerCase(Locale.ROOT);
	}

	private static void requireHashable(String password) {
		if (password.getBytes(StandardCharsets.UTF_8).length > PASSWORD_MAX_BYTES) {
			throw AuthErrors.passwordTooLong();
		}
	}

	static String displayName(String requested, String email) {
		String name = StringUtils.hasText(requested) ? requested.strip() : emailLocalPart(email);
		if (name.isEmpty()) {
			name = FALLBACK_NAME;
		}
		return name.length() <= AppUser.DISPLAY_NAME_MAX_LENGTH ? name
				: name.substring(0, AppUser.DISPLAY_NAME_MAX_LENGTH).strip();
	}

	private static String emailLocalPart(String email) {
		int at = email.indexOf('@');
		return (at >= 0 ? email.substring(0, at) : email).strip();
	}

}
