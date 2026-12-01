package com.ourdate.api.user;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * A person using OurDate. The id is the Supabase {@code auth.users} id (the JWT {@code sub}).
 * Rows are created by {@link UserProvisioner}, never by JPA inserts.
 */
@Entity
@Table(name = "app_user")
public class AppUser {

	public static final int DISPLAY_NAME_MAX_LENGTH = 80;

	public static final int AVATAR_URL_MAX_LENGTH = 2048;

	@Id
	private UUID id;

	@Column(name = "display_name", nullable = false, length = DISPLAY_NAME_MAX_LENGTH)
	private String displayName;

	@Column(name = "avatar_url", length = AVATAR_URL_MAX_LENGTH)
	private String avatarUrl;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	protected AppUser() {
	}

	public AppUser(UUID id, String displayName, String avatarUrl, Instant createdAt) {
		this.id = id;
		this.displayName = displayName;
		this.avatarUrl = avatarUrl;
		this.createdAt = createdAt;
	}

	public UUID getId() {
		return this.id;
	}

	public String getDisplayName() {
		return this.displayName;
	}

	public void setDisplayName(String displayName) {
		this.displayName = displayName;
	}

	public String getAvatarUrl() {
		return this.avatarUrl;
	}

	public Instant getCreatedAt() {
		return this.createdAt;
	}

}
