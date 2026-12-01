package com.ourdate.api.user;

import java.time.Instant;
import java.util.UUID;

import com.ourdate.api.export.ExportContributor;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** The {@code profile} section of the data export. */
@Component
@Order(0)
class ProfileExportContributor implements ExportContributor {

	record ProfileExport(UUID id, String displayName, String avatarUrl, Instant createdAt) {
	}

	private final AppUserRepository users;

	ProfileExportContributor(AppUserRepository users) {
		this.users = users;
	}

	@Override
	public String section() {
		return "profile";
	}

	@Override
	public Object export(UUID userId) {
		return this.users.findById(userId)
			.map(u -> new ProfileExport(u.getId(), u.getDisplayName(), u.getAvatarUrl(), u.getCreatedAt()))
			.orElse(null);
	}

}
