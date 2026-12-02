package com.ourdate.api.auth;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserCredentialRepository extends JpaRepository<UserCredential, UUID> {

	/** @param email already normalized ({@link AuthService#normalizeEmail}) */
	Optional<UserCredential> findByEmail(String email);

	/**
	 * Throws {@link org.springframework.dao.DataIntegrityViolationException} if the email is taken,
	 * also when two sign-ups race.
	 */
	@Modifying
	@Query(value = """
			INSERT INTO user_credential (user_id, email, password_hash)
			VALUES (:userId, :email, :passwordHash)
			""", nativeQuery = true)
	void insert(@Param("userId") UUID userId, @Param("email") String email,
			@Param("passwordHash") String passwordHash);

}
