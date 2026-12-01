package com.ourdate.api.couple;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.ourdate.api.couple.CoupleRepository.Member;
import com.ourdate.api.export.ExportContributor;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * The {@code couple} section of the data export: the user's membership. Of the partner, only the
 * display name the user already sees in the app.
 */
@Component
@Order(10)
class CoupleExportContributor implements ExportContributor {

	record CoupleExport(UUID coupleId, Instant coupleCreatedAt, String role, Instant joinedAt,
			String partnerDisplayName, InviteExport invite) {
	}

	record InviteExport(String code, Instant createdAt, Instant expiresAt) {
	}

	private final CoupleRepository couples;

	CoupleExportContributor(CoupleRepository couples) {
		this.couples = couples;
	}

	@Override
	public String section() {
		return "couple";
	}

	@Override
	public Object export(UUID userId) {
		return this.couples.findCoupleIdOf(userId).flatMap(this.couples::findCouple).map(couple -> {
			List<Member> members = this.couples.findMembers(couple.id());
			Member me = members.stream().filter(m -> m.userId().equals(userId)).findFirst().orElseThrow();
			String partnerName = members.stream()
				.filter(m -> !m.userId().equals(userId))
				.map(Member::displayName)
				.findFirst()
				.orElse(null);
			InviteExport invite = this.couples.findInviteOfCouple(couple.id())
				.filter(i -> i.createdBy().equals(userId))
				.map(i -> new InviteExport(i.code(), i.createdAt(), i.expiresAt()))
				.orElse(null);
			return new CoupleExport(couple.id(), couple.createdAt(), me.slot() == 1 ? "creator" : "partner",
					me.joinedAt(), partnerName, invite);
		}).orElse(null);
	}

}
