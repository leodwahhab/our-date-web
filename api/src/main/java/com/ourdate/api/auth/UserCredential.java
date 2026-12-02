package com.ourdate.api.auth;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * A user's sign-in email and password hash. Read-only through JPA: rows are created by
 * {@link UserCredentialRepository#insert}.
 */
@Entity
@Table(name = "user_credential")
public class UserCredential {

	public static final int EMAIL_MAX_LENGTH = 254;

	@Id
	@Column(name = "user_id")
	private UUID userId;

	@Column(nullable = false, length = EMAIL_MAX_LENGTH)
	private String email;

	@Column(name = "password_hash", nullable = false)
	private String passwordHash;

	@Column(name = "created_at", nullable = false, insertable = false, updatable = false)
	private Instant createdAt;

	protected UserCredential() {
	}

	public UUID getUserId() {
		return this.userId;
	}

	public String getEmail() {
		return this.email;
	}

	public String getPasswordHash() {
		return this.passwordHash;
	}

}
