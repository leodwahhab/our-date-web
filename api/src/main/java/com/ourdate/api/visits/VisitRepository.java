package com.ourdate.api.visits;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.ourdate.api.places.provider.PlaceCategory;
import com.ourdate.api.visits.VisitedOn.Precision;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** SQL for {@code visit} (V4__create_visits.sql). Callers own the transaction. */
@Repository
class VisitRepository {

	/** A row of {@code visit}. */
	record Visit(UUID id, UUID userId, UUID placeId, VisitedOn visitedOn, boolean withPartner, UUID coupleId,
			Integer rating, String note, UUID dateId, Instant createdAt, Instant updatedAt) {
	}

	/** The place a visit is at, as the map needs it. */
	record VisitPlace(UUID id, String provider, String providerId, String name, double lat, double lon,
			PlaceCategory category, String address) {
	}

	/** Who logged a visit, as the app shows people. */
	record Owner(UUID id, String displayName, String avatarUrl) {
	}

	/**
	 * A visit someone may see, with its place and owner. {@code joint} is computed for the viewer:
	 * the visit was made with a partner of the couple the viewer is in right now.
	 */
	record VisibleVisit(Visit visit, VisitPlace place, Owner owner, boolean joint) {
	}

	/**
	 * The viewer's current couple. A couple only has rows while it is active (leaving deletes them),
	 * so matching {@code visit.couple_id} against it is the whole "are they partners right now" check.
	 */
	private static final String VIEWER_COUPLE = "(SELECT vm.couple_id FROM couple_member vm WHERE vm.user_id = :viewer)";

	/**
	 * Visibility rule (docs/plan-visits.md): the owner always; another person only when the visit is
	 * joint ({@code with_partner}) and recorded for the couple both of them are in right now.
	 */
	private static final String VISIBLE_TO_VIEWER = """
			(v.user_id = :viewer
			 OR (v.with_partner AND v.couple_id = %1$s
			     AND v.user_id IN (SELECT om.user_id FROM couple_member om WHERE om.couple_id = %1$s)))
			""".formatted(VIEWER_COUPLE);

	private static final String SELECT_VISIBLE = """
			SELECT v.id, v.user_id, v.place_id, v.visited_on, v.visited_on_precision, v.with_partner, v.couple_id,
			  v.rating, v.note, v.date_id, v.created_at, v.updated_at,
			  p.provider, p.provider_id, p.name, p.lat, p.lon, p.category, p.address,
			  u.display_name, u.avatar_url,
			  (v.with_partner AND v.couple_id IS NOT DISTINCT FROM %s) AS joint
			FROM visit v
			JOIN place p ON p.id = v.place_id
			JOIN app_user u ON u.id = v.user_id
			""".formatted(VIEWER_COUPLE);

	private static final String ORDER = " ORDER BY v.visited_on DESC NULLS LAST, v.created_at DESC, v.id";

	private static final String VISIT_COLUMNS = "id, user_id, place_id, visited_on, visited_on_precision, with_partner, "
			+ "couple_id, rating, note, date_id, created_at, updated_at";

	private final JdbcClient jdbc;

	VisitRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	boolean placeExists(UUID placeId) {
		return this.jdbc.sql("SELECT EXISTS (SELECT 1 FROM place WHERE id = ?)").param(placeId).query(Boolean.class).single();
	}

	void insert(UUID id, UUID userId, UUID placeId, VisitedOn visitedOn, UUID coupleId, Integer rating, String note) {
		this.jdbc.sql("""
				INSERT INTO visit (id, user_id, place_id, visited_on, visited_on_precision, with_partner, couple_id,
				  rating, note)
				VALUES (:id, :user, :place, :on, :precision, :withPartner, :couple, :rating, :note)
				""")
			.param("id", id)
			.param("user", userId)
			.param("place", placeId)
			.param("on", visitedOn == null ? null : visitedOn.date(), Types.DATE)
			.param("precision", visitedOn == null ? null : visitedOn.precision().name(), Types.VARCHAR)
			.param("withPartner", coupleId != null)
			.param("couple", coupleId, Types.OTHER)
			.param("rating", rating, Types.SMALLINT)
			.param("note", note, Types.VARCHAR)
			.update();
	}

	/**
	 * Inserts a visit created by a confirmed date, unless this person already has one for that date
	 * and place.
	 * @return the new visit's id, or empty if it already existed
	 */
	Optional<UUID> insertForDate(UUID id, UUID userId, UUID placeId, UUID dateId, LocalDate visitedOn, UUID coupleId) {
		return this.jdbc.sql("""
				INSERT INTO visit (id, user_id, place_id, visited_on, visited_on_precision, with_partner, couple_id,
				  date_id)
				VALUES (:id, :user, :place, :on, :precision, :withPartner, :couple, :date)
				ON CONFLICT (date_id, user_id, place_id) WHERE date_id IS NOT NULL DO NOTHING
				RETURNING id
				""")
			.param("id", id)
			.param("user", userId)
			.param("place", placeId)
			.param("on", visitedOn, Types.DATE)
			.param("precision", visitedOn == null ? null : Precision.DAY.name(), Types.VARCHAR)
			.param("withPartner", coupleId != null)
			.param("couple", coupleId, Types.OTHER)
			.param("date", dateId)
			.query(UUID.class)
			.optional();
	}

	/** The visit, locked until the transaction ends. */
	Optional<Visit> lock(UUID id) {
		return this.jdbc.sql("SELECT " + VISIT_COLUMNS + " FROM visit v WHERE v.id = ? FOR UPDATE")
			.param(id)
			.query(VisitRepository::visit)
			.optional();
	}

	void update(UUID id, VisitedOn visitedOn, UUID coupleId, Integer rating, String note) {
		this.jdbc.sql("""
				UPDATE visit SET visited_on = :on, visited_on_precision = :precision, with_partner = :withPartner,
				  couple_id = :couple, rating = :rating, note = :note, updated_at = now()
				WHERE id = :id
				""")
			.param("id", id)
			.param("on", visitedOn == null ? null : visitedOn.date(), Types.DATE)
			.param("precision", visitedOn == null ? null : visitedOn.precision().name(), Types.VARCHAR)
			.param("withPartner", coupleId != null)
			.param("couple", coupleId, Types.OTHER)
			.param("rating", rating, Types.SMALLINT)
			.param("note", note, Types.VARCHAR)
			.update();
	}

	void delete(UUID id) {
		this.jdbc.sql("DELETE FROM visit WHERE id = ?").param(id).update();
	}

	/** One visit, if the viewer may see it. */
	Optional<VisibleVisit> findVisible(UUID viewer, UUID visitId) {
		return this.jdbc.sql(SELECT_VISIBLE + " WHERE v.id = :id AND " + VISIBLE_TO_VIEWER)
			.param("viewer", viewer)
			.param("id", visitId)
			.query(VisitRepository::visibleVisit)
			.optional();
	}

	/** Every visit the viewer may see (theirs and their partner's joint ones), newest first. */
	List<VisibleVisit> findVisibleTo(UUID viewer) {
		return this.jdbc.sql(SELECT_VISIBLE + " WHERE " + VISIBLE_TO_VIEWER + ORDER)
			.param("viewer", viewer)
			.query(VisitRepository::visibleVisit)
			.list();
	}

	/** The visits at one place the viewer may see, newest first. */
	List<VisibleVisit> findVisibleTo(UUID viewer, UUID placeId) {
		return this.jdbc.sql(SELECT_VISIBLE + " WHERE v.place_id = :place AND " + VISIBLE_TO_VIEWER + ORDER)
			.param("viewer", viewer)
			.param("place", placeId)
			.query(VisitRepository::visibleVisit)
			.list();
	}

	/** Only the user's own visits (for the export). */
	List<VisibleVisit> findOwnedBy(UUID userId) {
		return this.jdbc.sql(SELECT_VISIBLE + " WHERE v.user_id = :viewer" + ORDER)
			.param("viewer", userId)
			.query(VisitRepository::visibleVisit)
			.list();
	}

	private static Visit visit(ResultSet rs, int rowNum) throws SQLException {
		LocalDate on = rs.getObject("visited_on", LocalDate.class);
		VisitedOn visitedOn = on == null ? null
				: new VisitedOn(on, Precision.valueOf(rs.getString("visited_on_precision")));
		int rating = rs.getInt("rating");
		Integer ratingOrNull = rs.wasNull() ? null : rating;
		return new Visit(rs.getObject("id", UUID.class), rs.getObject("user_id", UUID.class),
				rs.getObject("place_id", UUID.class), visitedOn, rs.getBoolean("with_partner"),
				rs.getObject("couple_id", UUID.class), ratingOrNull, rs.getString("note"),
				rs.getObject("date_id", UUID.class), instant(rs, "created_at"), instant(rs, "updated_at"));
	}

	private static VisibleVisit visibleVisit(ResultSet rs, int rowNum) throws SQLException {
		Visit visit = visit(rs, rowNum);
		VisitPlace place = new VisitPlace(visit.placeId(), rs.getString("provider"), rs.getString("provider_id"),
				rs.getString("name"), rs.getDouble("lat"), rs.getDouble("lon"), category(rs.getString("category")),
				rs.getString("address"));
		Owner owner = new Owner(visit.userId(), rs.getString("display_name"), rs.getString("avatar_url"));
		return new VisibleVisit(visit, place, owner, rs.getBoolean("joint"));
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

}
