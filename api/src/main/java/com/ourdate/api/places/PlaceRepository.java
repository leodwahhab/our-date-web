package com.ourdate.api.places;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.ourdate.api.places.provider.LatLon;
import com.ourdate.api.places.provider.PlaceCategory;
import com.ourdate.api.places.provider.PlaceRef;
import com.ourdate.api.places.provider.ProviderPlace;
import org.springframework.jdbc.core.SqlParameterValue;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** SQL for {@code place} and {@code user_place} (V3__create_places.sql). Callers own the transaction. */
@Repository
class PlaceRepository {

	/** A row of {@code place}. */
	record Place(UUID id, ProviderPlace snapshot, boolean verified) {
	}

	/** One user's flags on a place. */
	record Flags(boolean favorite, boolean wantToGo, Instant favoritedAt, Instant wantToGoAt) {

		static final Flags NONE = new Flags(false, false, null, null);

		boolean any() {
			return this.favorite || this.wantToGo;
		}

	}

	/** A flag row joined with its place. */
	record FlaggedPlace(UUID userId, Place place, Flags flags) {
	}

	private static final String PLACE_COLUMNS = "p.id, p.provider, p.provider_id, p.name, p.lat, p.lon, p.category, "
			+ "p.address, p.snapshot_verified";

	private final JdbcClient jdbc;

	PlaceRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	Optional<Place> findById(UUID id) {
		return this.jdbc.sql("SELECT " + PLACE_COLUMNS + " FROM place p WHERE p.id = ?")
			.param(id)
			.query(PlaceRepository::place)
			.optional();
	}

	Optional<Place> findByRef(PlaceRef ref) {
		return this.jdbc.sql("SELECT " + PLACE_COLUMNS + " FROM place p WHERE p.provider = ? AND p.provider_id = ?")
			.params(ref.provider(), ref.providerId())
			.query(PlaceRepository::place)
			.optional();
	}

	/** Inserts unless the ref exists (a concurrent first interaction may win; then nothing happens). */
	void insertIfAbsent(UUID id, ProviderPlace snapshot, boolean verified) {
		this.jdbc.sql("""
				INSERT INTO place (id, provider, provider_id, name, lat, lon, category, address, snapshot_verified)
				VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
				ON CONFLICT (provider, provider_id) DO NOTHING
				""")
			.params(id, snapshot.ref().provider(), snapshot.ref().providerId(), snapshot.name(),
					snapshot.location().lat(), snapshot.location().lon(), snapshot.category().name(),
					snapshot.address(), verified)
			.update();
	}

	/** Replaces the snapshot with one the provider confirmed. */
	void updateVerifiedSnapshot(UUID id, ProviderPlace snapshot) {
		this.jdbc.sql("""
				UPDATE place SET name = ?, lat = ?, lon = ?, category = ?, address = ?, snapshot_verified = true,
				  snapshot_updated_at = now()
				WHERE id = ?
				""")
			.params(snapshot.name(), snapshot.location().lat(), snapshot.location().lon(), snapshot.category().name(),
					snapshot.address(), id)
			.update();
	}

	/** The user's flags on the place, locked until the transaction ends. */
	Flags lockFlags(UUID userId, UUID placeId) {
		return this.jdbc.sql("""
				SELECT favorite, want_to_go, favorited_at, want_to_go_at FROM user_place
				WHERE user_id = ? AND place_id = ? FOR UPDATE
				""").params(userId, placeId).query(PlaceRepository::flags).optional().orElse(Flags.NONE);
	}

	/** Writes the flags; a row with both flags off is deleted. */
	void saveFlags(UUID userId, UUID placeId, Flags flags) {
		if (!flags.any()) {
			this.jdbc.sql("DELETE FROM user_place WHERE user_id = ? AND place_id = ?").params(userId, placeId).update();
			return;
		}
		this.jdbc.sql("""
				INSERT INTO user_place (user_id, place_id, favorite, want_to_go, favorited_at, want_to_go_at, updated_at)
				VALUES (?, ?, ?, ?, ?, ?, now())
				ON CONFLICT (user_id, place_id) DO UPDATE SET favorite = EXCLUDED.favorite,
				  want_to_go = EXCLUDED.want_to_go, favorited_at = EXCLUDED.favorited_at,
				  want_to_go_at = EXCLUDED.want_to_go_at, updated_at = now()
				""")
			.params(userId, placeId, flags.favorite(), flags.wantToGo(), timestamp(flags.favoritedAt()),
					timestamp(flags.wantToGoAt()))
			.update();
	}

	/** Flag rows of the given users on one place. */
	List<FlaggedPlace> findFlags(UUID placeId, List<UUID> userIds) {
		return this.jdbc.sql("SELECT up.user_id, up.favorite, up.want_to_go, up.favorited_at, up.want_to_go_at, "
				+ PLACE_COLUMNS + " FROM user_place up JOIN place p ON p.id = up.place_id "
				+ "WHERE up.place_id = :place AND up.user_id IN (:users)")
			.param("place", placeId)
			.param("users", userIds)
			.query(PlaceRepository::flaggedPlace)
			.list();
	}

	/**
	 * Every flag row of the user and of their current partner (if any), with the place. The
	 * partner is resolved in SQL from {@code couple_member}, so only the current couple counts.
	 */
	List<FlaggedPlace> findFlagsOfUserAndPartner(UUID userId) {
		return this.jdbc.sql("SELECT up.user_id, up.favorite, up.want_to_go, up.favorited_at, up.want_to_go_at, "
				+ PLACE_COLUMNS + """
						 FROM user_place up JOIN place p ON p.id = up.place_id
						WHERE up.user_id = :me OR up.user_id IN (
						  SELECT pm.user_id FROM couple_member m
						  JOIN couple_member pm ON pm.couple_id = m.couple_id AND pm.user_id <> m.user_id
						  WHERE m.user_id = :me)
						ORDER BY p.name, p.id
						""")
			.param("me", userId)
			.query(PlaceRepository::flaggedPlace)
			.list();
	}

	/** Only the user's own flag rows (for the export). */
	List<FlaggedPlace> findFlagsOfUser(UUID userId) {
		return this.jdbc.sql("SELECT up.user_id, up.favorite, up.want_to_go, up.favorited_at, up.want_to_go_at, "
				+ PLACE_COLUMNS + " FROM user_place up JOIN place p ON p.id = up.place_id WHERE up.user_id = ? "
				+ "ORDER BY p.name, p.id")
			.param(userId)
			.query(PlaceRepository::flaggedPlace)
			.list();
	}

	/** Display name and avatar the app already shows for a user. */
	record Profile(String displayName, String avatarUrl) {
	}

	Optional<Profile> findProfile(UUID userId) {
		return this.jdbc.sql("SELECT display_name, avatar_url FROM app_user WHERE id = ?")
			.param(userId)
			.query((rs, n) -> new Profile(rs.getString("display_name"), rs.getString("avatar_url")))
			.optional();
	}

	private static Place place(ResultSet rs, int rowNum) throws SQLException {
		ProviderPlace snapshot = new ProviderPlace(new PlaceRef(rs.getString("provider"), rs.getString("provider_id")),
				rs.getString("name"), new LatLon(rs.getDouble("lat"), rs.getDouble("lon")),
				category(rs.getString("category")), rs.getString("address"));
		return new Place(rs.getObject("id", UUID.class), snapshot, rs.getBoolean("snapshot_verified"));
	}

	private static Flags flags(ResultSet rs, int rowNum) throws SQLException {
		return new Flags(rs.getBoolean("favorite"), rs.getBoolean("want_to_go"), instant(rs, "favorited_at"),
				instant(rs, "want_to_go_at"));
	}

	private static FlaggedPlace flaggedPlace(ResultSet rs, int rowNum) throws SQLException {
		return new FlaggedPlace(rs.getObject("user_id", UUID.class), place(rs, rowNum), flags(rs, rowNum));
	}

	private static PlaceCategory category(String value) {
		try {
			return PlaceCategory.valueOf(value);
		}
		catch (IllegalArgumentException ex) {
			return PlaceCategory.OTHER;
		}
	}

	private static Instant instant(ResultSet rs, String column) throws SQLException {
		OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
		return value == null ? null : value.toInstant();
	}

	private static SqlParameterValue timestamp(Instant instant) {
		return new SqlParameterValue(Types.TIMESTAMP_WITH_TIMEZONE,
				instant == null ? null : OffsetDateTime.ofInstant(instant, ZoneOffset.UTC));
	}

}
