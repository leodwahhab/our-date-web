package com.ourdate.api.couple;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** SQL for the couple tables (V2__create_couples.sql). Callers own the transaction. */
@Repository
class CoupleRepository {

	/** Unique index: one couple per user. */
	static final String ONE_COUPLE_PER_USER = "couple_member_one_couple_per_user";

	record Couple(UUID id, Instant createdAt) {
	}

	record Member(UUID userId, int slot, Instant joinedAt, String displayName, String avatarUrl) {
	}

	record Invite(String code, UUID coupleId, UUID createdBy, Instant createdAt, Instant expiresAt) {
	}

	private final JdbcClient jdbc;

	CoupleRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	Optional<UUID> findCoupleIdOf(UUID userId) {
		return this.jdbc.sql("SELECT couple_id FROM couple_member WHERE user_id = ?")
			.param(userId)
			.query(UUID.class)
			.optional();
	}

	/** The other member of the user's couple, if any. */
	Optional<UUID> findPartnerOf(UUID userId) {
		return this.jdbc.sql("""
				SELECT p.user_id FROM couple_member m
				JOIN couple_member p ON p.couple_id = m.couple_id AND p.user_id <> m.user_id
				WHERE m.user_id = ?
				""").param(userId).query(UUID.class).optional();
	}

	Optional<Couple> findCouple(UUID coupleId) {
		return this.jdbc.sql("SELECT id, created_at FROM couple WHERE id = ?")
			.param(coupleId)
			.query(CoupleRepository::couple)
			.optional();
	}

	/**
	 * Locks the couple row until the transaction ends ({@code SELECT ... FOR UPDATE}). Every change
	 * to a couple's members or invite takes this lock first, so joins, leaves and invite changes on
	 * the same couple run one at a time.
	 * @return the couple, or empty if it no longer exists
	 */
	Optional<Couple> lockCouple(UUID coupleId) {
		return this.jdbc.sql("SELECT id, created_at FROM couple WHERE id = ? FOR UPDATE")
			.param(coupleId)
			.query(CoupleRepository::couple)
			.optional();
	}

	/** Members with their profile, creator first. */
	List<Member> findMembers(UUID coupleId) {
		return this.jdbc.sql("""
				SELECT m.user_id, m.slot, m.joined_at, u.display_name, u.avatar_url
				FROM couple_member m JOIN app_user u ON u.id = m.user_id
				WHERE m.couple_id = ?
				ORDER BY m.slot
				""")
			.param(coupleId)
			.query((rs, n) -> new Member(rs.getObject("user_id", UUID.class), rs.getInt("slot"),
					instant(rs, "joined_at"), rs.getString("display_name"), rs.getString("avatar_url")))
			.list();
	}

	void insertCouple(UUID coupleId) {
		this.jdbc.sql("INSERT INTO couple (id) VALUES (?)").param(coupleId).update();
	}

	/** @throws org.springframework.dao.DuplicateKeyException on a unique constraint violation */
	void insertMember(UUID coupleId, UUID userId, int slot) {
		this.jdbc.sql("INSERT INTO couple_member (couple_id, user_id, slot) VALUES (?, ?, ?)")
			.params(coupleId, userId, slot)
			.update();
	}

	Optional<Invite> findInvite(String code) {
		return this.jdbc.sql("SELECT code, couple_id, created_by, created_at, expires_at FROM invite WHERE code = ?")
			.param(code)
			.query(CoupleRepository::invite)
			.optional();
	}

	Optional<Invite> findInviteOfCouple(UUID coupleId) {
		return this.jdbc
			.sql("SELECT code, couple_id, created_by, created_at, expires_at FROM invite WHERE couple_id = ?")
			.param(coupleId)
			.query(CoupleRepository::invite)
			.optional();
	}

	/**
	 * Replaces the couple's invite, so the old code stops working.
	 * @return false if the new code is already taken by another couple (pick another)
	 */
	boolean replaceInvite(UUID coupleId, String code, UUID createdBy, Instant expiresAt) {
		deleteInviteOfCouple(coupleId);
		return this.jdbc.sql("""
				INSERT INTO invite (code, couple_id, created_by, expires_at) VALUES (?, ?, ?, ?)
				ON CONFLICT (code) DO NOTHING
				""")
			.params(code, coupleId, createdBy, OffsetDateTime.ofInstant(expiresAt, ZoneOffset.UTC))
			.update() == 1;
	}

	void deleteInviteOfCouple(UUID coupleId) {
		this.jdbc.sql("DELETE FROM invite WHERE couple_id = ?").param(coupleId).update();
	}

	/** Deletes the couple. Its members and invite go with it (ON DELETE CASCADE). */
	void deleteCouple(UUID coupleId) {
		this.jdbc.sql("DELETE FROM couple WHERE id = ?").param(coupleId).update();
	}

	private static Couple couple(ResultSet rs, int rowNum) throws SQLException {
		return new Couple(rs.getObject("id", UUID.class), instant(rs, "created_at"));
	}

	private static Invite invite(ResultSet rs, int rowNum) throws SQLException {
		return new Invite(rs.getString("code"), rs.getObject("couple_id", UUID.class),
				rs.getObject("created_by", UUID.class), instant(rs, "created_at"), instant(rs, "expires_at"));
	}

	private static Instant instant(ResultSet rs, String column) throws SQLException {
		return rs.getObject(column, OffsetDateTime.class).toInstant();
	}

}
