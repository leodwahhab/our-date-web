package com.ourdate.api.dates;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.ourdate.api.places.provider.PlaceCategory;
import com.ourdate.api.places.provider.TravelMode;
import org.springframework.jdbc.core.SqlParameterValue;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * SQL for {@code date_plan}, {@code date_stop} and {@code date_note} (V5__create_dates.sql).
 * Callers own the transaction.
 */
@Repository
class DateRepository {

	enum Status {

		PLANNED, DONE, CANCELLED

	}

	/** A row of {@code date_plan}. Exactly one of {@code coupleId} / {@code ownerUserId} is set. */
	record DateRow(UUID id, UUID coupleId, UUID ownerUserId, String title, Instant startsAt, Status status,
			TravelMode travelMode, UUID createdBy, UUID updatedBy, Instant createdAt, Instant updatedAt) {

		boolean shared() {
			return this.coupleId != null;
		}

	}

	/** A stop's place, as the map needs it. */
	record StopPlace(UUID id, String provider, String providerId, String name, double lat, double lon,
			PlaceCategory category, String address) {
	}

	/** Someone as the app shows people. */
	record Person(UUID id, String displayName, String avatarUrl) {
	}

	/** A note and its author. */
	record Note(Person author, String body, Instant updatedAt) {
	}

	/**
	 * Who may see a date: its owner (personal dates), or anyone in its couple right now (shared
	 * dates). A couple only has rows while it is active, so this is the whole membership check.
	 */
	static final String VISIBLE_TO_VIEWER = """
			(d.owner_user_id = :viewer
			 OR d.couple_id = (SELECT vm.couple_id FROM couple_member vm WHERE vm.user_id = :viewer))
			""";

	private static final String DATE_COLUMNS = "d.id, d.couple_id, d.owner_user_id, d.title, d.starts_at, d.status, "
			+ "d.travel_mode, d.created_by, d.updated_by, d.created_at, d.updated_at";

	private final JdbcClient jdbc;

	DateRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** The ids among {@code placeIds} that exist. */
	Set<UUID> existingPlaces(Collection<UUID> placeIds) {
		if (placeIds.isEmpty()) {
			return Set.of();
		}
		return Set.copyOf(this.jdbc.sql("SELECT id FROM place WHERE id IN (:ids)")
			.param("ids", List.copyOf(placeIds))
			.query(UUID.class)
			.list());
	}

	void insert(DateRow d) {
		this.jdbc.sql("""
				INSERT INTO date_plan (id, couple_id, owner_user_id, title, starts_at, status, travel_mode, created_by,
				  updated_by, created_at, updated_at)
				VALUES (:id, :couple, :owner, :title, :startsAt, :status, :mode, :createdBy, :updatedBy, :createdAt,
				  :updatedAt)
				""")
			.param("id", d.id())
			.param("couple", d.coupleId(), Types.OTHER)
			.param("owner", d.ownerUserId(), Types.OTHER)
			.param("title", d.title())
			.param("startsAt", timestamp(d.startsAt()))
			.param("status", d.status().name())
			.param("mode", d.travelMode().name())
			.param("createdBy", d.createdBy(), Types.OTHER)
			.param("updatedBy", d.updatedBy(), Types.OTHER)
			.param("createdAt", timestamp(d.createdAt()))
			.param("updatedAt", timestamp(d.updatedAt()))
			.update();
	}

	/** Last write wins: overwrites the plan's fields. */
	void update(UUID id, String title, Instant startsAt, TravelMode mode, UUID updatedBy) {
		this.jdbc.sql("""
				UPDATE date_plan SET title = :title, starts_at = :startsAt, travel_mode = :mode, updated_by = :by,
				  updated_at = now()
				WHERE id = :id
				""")
			.param("id", id)
			.param("title", title)
			.param("startsAt", timestamp(startsAt))
			.param("mode", mode.name())
			.param("by", updatedBy)
			.update();
	}

	void setStatus(UUID id, Status status, UUID updatedBy) {
		this.jdbc.sql("UPDATE date_plan SET status = :status, updated_by = :by, updated_at = now() WHERE id = :id")
			.param("id", id)
			.param("status", status.name())
			.param("by", updatedBy)
			.update();
	}

	/** Marks the date as changed (e.g. after its stops changed). */
	void touch(UUID id, UUID updatedBy) {
		this.jdbc.sql("UPDATE date_plan SET updated_by = :by, updated_at = now() WHERE id = :id")
			.param("id", id)
			.param("by", updatedBy)
			.update();
	}

	void delete(UUID id) {
		this.jdbc.sql("DELETE FROM date_plan WHERE id = ?").param(id).update();
	}

	/** The date, if the viewer may see it, locked until the transaction ends. */
	Optional<DateRow> lockVisible(UUID viewer, UUID id) {
		return this.jdbc.sql("SELECT " + DATE_COLUMNS + " FROM date_plan d WHERE d.id = :id AND " + VISIBLE_TO_VIEWER
				+ " FOR UPDATE OF d")
			.param("viewer", viewer)
			.param("id", id)
			.query(DateRepository::dateRow)
			.optional();
	}

	Optional<DateRow> findVisible(UUID viewer, UUID id) {
		return this.jdbc.sql("SELECT " + DATE_COLUMNS + " FROM date_plan d WHERE d.id = :id AND " + VISIBLE_TO_VIEWER)
			.param("viewer", viewer)
			.param("id", id)
			.query(DateRepository::dateRow)
			.optional();
	}

	/**
	 * The dates the viewer may see.
	 * @param from only dates starting at or after this instant ({@code null}: no lower bound)
	 * @param before only dates starting before this instant ({@code null}: no upper bound)
	 * @param newestFirst sort by start time descending instead of ascending
	 */
	List<DateRow> findVisibleTo(UUID viewer, Instant from, Instant before, boolean newestFirst) {
		StringBuilder sql = new StringBuilder("SELECT " + DATE_COLUMNS + " FROM date_plan d WHERE " + VISIBLE_TO_VIEWER);
		if (from != null) {
			sql.append(" AND d.starts_at >= :from");
		}
		if (before != null) {
			sql.append(" AND d.starts_at < :before");
		}
		sql.append(newestFirst ? " ORDER BY d.starts_at DESC, d.id" : " ORDER BY d.starts_at, d.id");
		var spec = this.jdbc.sql(sql.toString()).param("viewer", viewer);
		if (from != null) {
			spec = spec.param("from", timestamp(from));
		}
		if (before != null) {
			spec = spec.param("before", timestamp(before));
		}
		return spec.query(DateRepository::dateRow).list();
	}

	/** A couple's shared dates (for the leave flow). */
	List<DateRow> findOfCouple(UUID coupleId) {
		return this.jdbc.sql("SELECT " + DATE_COLUMNS + " FROM date_plan d WHERE d.couple_id = ? ORDER BY d.starts_at, d.id")
			.param(coupleId)
			.query(DateRepository::dateRow)
			.list();
	}

	/** Replaces the stops with {@code placeIds}, in order. */
	void replaceStops(UUID dateId, List<UUID> placeIds) {
		this.jdbc.sql("DELETE FROM date_stop WHERE date_id = ?").param(dateId).update();
		for (int i = 0; i < placeIds.size(); i++) {
			this.jdbc.sql("INSERT INTO date_stop (date_id, position, place_id) VALUES (?, ?, ?)")
				.params(dateId, i, placeIds.get(i))
				.update();
		}
	}

	/** Stop place ids of one date, in order. */
	List<UUID> stopPlaceIds(UUID dateId) {
		return this.jdbc.sql("SELECT place_id FROM date_stop WHERE date_id = ? ORDER BY position")
			.param(dateId)
			.query(UUID.class)
			.list();
	}

	/** The stops of each date, in order. Dates without stops are absent from the map. */
	Map<UUID, List<StopPlace>> stopsOf(Collection<UUID> dateIds) {
		Map<UUID, List<StopPlace>> result = new LinkedHashMap<>();
		if (dateIds.isEmpty()) {
			return result;
		}
		this.jdbc.sql("""
				SELECT s.date_id, p.id, p.provider, p.provider_id, p.name, p.lat, p.lon, p.category, p.address
				FROM date_stop s JOIN place p ON p.id = s.place_id
				WHERE s.date_id IN (:ids)
				ORDER BY s.date_id, s.position
				""")
			.param("ids", List.copyOf(dateIds))
			.query((rs, n) -> Map.entry(rs.getObject("date_id", UUID.class),
					new StopPlace(rs.getObject("id", UUID.class), rs.getString("provider"), rs.getString("provider_id"),
							rs.getString("name"), rs.getDouble("lat"), rs.getDouble("lon"),
							category(rs.getString("category")), rs.getString("address"))))
			.list()
			.forEach(e -> result.computeIfAbsent(e.getKey(), k -> new ArrayList<>()).add(e.getValue()));
		return result;
	}

	/** Sets (or, with a {@code null} body, removes) the author's note on a date. */
	void setNote(UUID dateId, UUID authorId, String body) {
		if (body == null) {
			this.jdbc.sql("DELETE FROM date_note WHERE date_id = ? AND author_id = ?").params(dateId, authorId).update();
			return;
		}
		this.jdbc.sql("""
				INSERT INTO date_note (date_id, author_id, body, updated_at) VALUES (?, ?, ?, now())
				ON CONFLICT (date_id, author_id) DO UPDATE SET body = EXCLUDED.body, updated_at = now()
				WHERE date_note.body IS DISTINCT FROM EXCLUDED.body
				""")
			.params(dateId, authorId, body)
			.update();
	}

	/** The notes of each date, oldest first. */
	Map<UUID, List<Note>> notesOf(Collection<UUID> dateIds) {
		Map<UUID, List<Note>> result = new LinkedHashMap<>();
		if (dateIds.isEmpty()) {
			return result;
		}
		this.jdbc.sql("""
				SELECT n.date_id, n.author_id, n.body, n.updated_at, u.display_name, u.avatar_url
				FROM date_note n JOIN app_user u ON u.id = n.author_id
				WHERE n.date_id IN (:ids)
				ORDER BY n.date_id, n.updated_at, n.author_id
				""")
			.param("ids", List.copyOf(dateIds))
			.query((rs, n) -> Map.entry(rs.getObject("date_id", UUID.class),
					new Note(new Person(rs.getObject("author_id", UUID.class), rs.getString("display_name"),
							rs.getString("avatar_url")), rs.getString("body"), instant(rs, "updated_at"))))
			.list()
			.forEach(e -> result.computeIfAbsent(e.getKey(), k -> new ArrayList<>()).add(e.getValue()));
		return result;
	}

	/** Names and photos of the given people (e.g. who created / last changed dates). */
	Map<UUID, Person> people(Collection<UUID> ids) {
		Map<UUID, Person> result = new LinkedHashMap<>();
		if (ids.isEmpty()) {
			return result;
		}
		this.jdbc.sql("SELECT id, display_name, avatar_url FROM app_user WHERE id IN (:ids)")
			.param("ids", List.copyOf(ids))
			.query((rs, n) -> new Person(rs.getObject("id", UUID.class), rs.getString("display_name"),
					rs.getString("avatar_url")))
			.list()
			.forEach(p -> result.put(p.id(), p));
		return result;
	}

	/**
	 * Copies a shared date into a personal date for {@code ownerId}: same plan, status and stops,
	 * and only that person's own note. Their visits created by confirming the original now point at
	 * the copy.
	 */
	void copyForMember(UUID originalId, UUID copyId, UUID ownerId) {
		this.jdbc.sql("""
				INSERT INTO date_plan (id, couple_id, owner_user_id, title, starts_at, status, travel_mode, created_by,
				  updated_by, created_at, updated_at)
				SELECT :copy, NULL, :owner, title, starts_at, status, travel_mode, created_by, updated_by, created_at,
				  updated_at
				FROM date_plan WHERE id = :original
				""").param("copy", copyId).param("owner", ownerId).param("original", originalId).update();
		this.jdbc.sql("""
				INSERT INTO date_stop (date_id, position, place_id)
				SELECT :copy, position, place_id FROM date_stop WHERE date_id = :original
				""").param("copy", copyId).param("original", originalId).update();
		this.jdbc.sql("""
				INSERT INTO date_note (date_id, author_id, body, updated_at)
				SELECT :copy, author_id, body, updated_at FROM date_note WHERE date_id = :original AND author_id = :owner
				""").param("copy", copyId).param("owner", ownerId).param("original", originalId).update();
		this.jdbc.sql("UPDATE visit SET date_id = :copy WHERE date_id = :original AND user_id = :owner")
			.param("copy", copyId)
			.param("owner", ownerId)
			.param("original", originalId)
			.update();
	}

	/** The dates the user's export includes: their personal dates and their couple's dates. */
	List<DateRow> findExportableFor(UUID userId) {
		return findVisibleTo(userId, null, null, false);
	}

	private static DateRow dateRow(ResultSet rs, int rowNum) throws SQLException {
		return new DateRow(rs.getObject("id", UUID.class), rs.getObject("couple_id", UUID.class),
				rs.getObject("owner_user_id", UUID.class), rs.getString("title"), instant(rs, "starts_at"),
				Status.valueOf(rs.getString("status")), TravelMode.valueOf(rs.getString("travel_mode")),
				rs.getObject("created_by", UUID.class), rs.getObject("updated_by", UUID.class),
				instant(rs, "created_at"), instant(rs, "updated_at"));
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
		return new SqlParameterValue(Types.TIMESTAMP_WITH_TIMEZONE, OffsetDateTime.ofInstant(instant, ZoneOffset.UTC));
	}

}
