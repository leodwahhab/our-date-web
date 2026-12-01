package com.ourdate.api.user;

import java.util.UUID;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Creates the caller's {@code app_user} row on their first authenticated request. */
@Service
public class UserProvisioner {

	private final AppUserRepository users;

	public UserProvisioner(AppUserRepository users) {
		this.users = users;
	}

	/** Idempotent and race-safe: concurrent first requests insert at most one row. */
	@Transactional
	public void ensureProvisioned(Jwt jwt) {
		UUID id = UUID.fromString(jwt.getSubject());
		if (this.users.existsById(id)) {
			return;
		}
		JwtProfile profile = JwtProfile.from(jwt);
		this.users.insertIfAbsent(id, profile.displayName(), profile.avatarUrl());
	}

}
