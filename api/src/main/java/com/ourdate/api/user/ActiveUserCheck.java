package com.ourdate.api.user;

import java.util.UUID;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Rejects valid tokens whose account no longer exists. Access tokens are stateless and outlive
 * "Delete my account", so the signature alone is not enough. Users are created at sign-up
 * ({@code AuthService}), never here.
 */
@Service
public class ActiveUserCheck {

	private final AppUserRepository users;

	public ActiveUserCheck(AppUserRepository users) {
		this.users = users;
	}

	/** @throws AccountGoneException if the token's user was deleted */
	@Transactional(readOnly = true)
	public void requireActive(Jwt jwt) {
		if (!this.users.existsById(UUID.fromString(jwt.getSubject()))) {
			throw new AccountGoneException();
		}
	}

	/** The token is valid but its account was deleted. */
	public static class AccountGoneException extends RuntimeException {

		public AccountGoneException() {
			super("The account for this token no longer exists");
		}

	}

}
