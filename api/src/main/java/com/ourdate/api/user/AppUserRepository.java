package com.ourdate.api.user;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AppUserRepository extends JpaRepository<AppUser, UUID> {

	/**
	 * Creates the row unless it exists. Safe under concurrent first requests for the same user.
	 * @return 1 if a row was inserted, 0 if it already existed
	 */
	@Modifying
	@Query(value = """
			INSERT INTO app_user (id, display_name, avatar_url)
			VALUES (:id, :displayName, :avatarUrl)
			ON CONFLICT (id) DO NOTHING
			""", nativeQuery = true)
	int insertIfAbsent(@Param("id") UUID id, @Param("displayName") String displayName,
			@Param("avatarUrl") String avatarUrl);

	/** @return the number of rows deleted (0 if the user did not exist) */
	@Modifying(clearAutomatically = true)
	@Query("DELETE FROM AppUser u WHERE u.id = :id")
	int deleteRowById(@Param("id") UUID id);

}
