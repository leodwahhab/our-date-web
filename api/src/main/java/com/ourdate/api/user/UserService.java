package com.ourdate.api.user;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UserService {

	private final AppUserRepository users;

	public UserService(AppUserRepository users) {
		this.users = users;
	}

	@Transactional(readOnly = true)
	public AppUser get(UUID id) {
		return find(id);
	}

	@Transactional
	public AppUser updateDisplayName(UUID id, String displayName) {
		AppUser user = find(id);
		user.setDisplayName(displayName.strip());
		return user;
	}

	private AppUser find(UUID id) {
		// Only missing if the account was deleted mid-request.
		return this.users.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
	}

}
