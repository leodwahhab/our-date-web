package com.ourdate.api.couple;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import com.ourdate.api.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

/** The database-level couple rules (V2__create_couples.sql), independent of the service. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class CoupleSchemaIntegrationTest {

	@Autowired
	JdbcTemplate jdbc;

	UUID newUser() {
		UUID id = UUID.randomUUID();
		jdbc.update("INSERT INTO app_user (id, display_name) VALUES (?, ?)", id, "User " + id);
		return id;
	}

	UUID newCouple() {
		UUID id = UUID.randomUUID();
		jdbc.update("INSERT INTO couple (id) VALUES (?)", id);
		return id;
	}

	void addMember(UUID coupleId, UUID userId, int slot) {
		jdbc.update("INSERT INTO couple_member (couple_id, user_id, slot) VALUES (?, ?, ?)", coupleId, userId, slot);
	}

	@Test
	void aUserCanBeInOnlyOneCouple() {
		UUID ana = newUser();
		addMember(newCouple(), ana, 1);

		assertThatThrownBy(() -> addMember(newCouple(), ana, 1))
			.isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("couple_member_one_couple_per_user");
	}

	@Test
	void aCoupleHasAtMostTwoMembers() {
		UUID couple = newCouple();
		addMember(couple, newUser(), 1);
		addMember(couple, newUser(), 2);

		assertThatThrownBy(() -> addMember(couple, newUser(), 2))
			.isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("couple_member_couple_slot_key");
		assertThatThrownBy(() -> addMember(couple, newUser(), 3))
			.isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("couple_member_slot_check");
	}

	@Test
	void aCoupleHasOneLiveInvite() {
		UUID ana = newUser();
		UUID couple = newCouple();
		addMember(couple, ana, 1);
		Timestamp expires = Timestamp.from(Instant.now().plus(7, ChronoUnit.DAYS));
		jdbc.update("INSERT INTO invite (code, couple_id, created_by, expires_at) VALUES (?, ?, ?, ?)",
				"AAAAAAAA", couple, ana, expires);

		assertThatThrownBy(() -> jdbc.update(
				"INSERT INTO invite (code, couple_id, created_by, expires_at) VALUES (?, ?, ?, ?)", "BBBBBBBB",
				couple, ana, expires))
			.isInstanceOf(DataIntegrityViolationException.class)
			.hasMessageContaining("invite_one_per_couple");
	}

	@Test
	void deletingAUserOrCoupleCascades() {
		UUID ana = newUser();
		UUID bruno = newUser();
		UUID couple = newCouple();
		addMember(couple, ana, 1);
		addMember(couple, bruno, 2);
		jdbc.update("INSERT INTO invite (code, couple_id, created_by, expires_at) VALUES (?, ?, ?, now())",
				"CCCCCCCC", couple, ana);

		jdbc.update("DELETE FROM app_user WHERE id = ?", ana);
		assertThat(count("SELECT count(*) FROM couple_member WHERE couple_id = ?", couple)).isEqualTo(1);
		assertThat(count("SELECT count(*) FROM invite WHERE couple_id = ?", couple)).isZero();

		jdbc.update("DELETE FROM couple WHERE id = ?", couple);
		assertThat(count("SELECT count(*) FROM couple_member WHERE couple_id = ?", couple)).isZero();
		assertThat(count("SELECT count(*) FROM app_user WHERE id = ?", bruno)).isEqualTo(1);
	}

	@Test
	void rowLevelSecurityIsEnabled() {
		assertThat(jdbc.queryForList("""
				SELECT relname FROM pg_class
				WHERE relname IN ('couple', 'couple_member', 'invite') AND relrowsecurity
				""", String.class)).containsExactlyInAnyOrder("couple", "couple_member", "invite");
	}

	int count(String sql, Object... args) {
		return jdbc.queryForObject(sql, Integer.class, args);
	}

}
