package com.ourdate.api.dates;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.ourdate.api.dates.DateRepository.DateRow;
import com.ourdate.api.dates.DateRepository.Note;
import com.ourdate.api.dates.DateRepository.StopPlace;
import com.ourdate.api.export.ExportContributor;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * The {@code dates} section of the data export: the user's personal dates and their couple's
 * shared dates (the plan is theirs too), with only the user's own note, never the partner's.
 */
@Component
@Order(120)
class DateExportContributor implements ExportContributor {

	record StopExport(int position, UUID placeId, String provider, String providerId, String placeName, double lat,
			double lon, String category, String address) {
	}

	record DateExport(UUID id, String title, Instant startsAt, String status, String travelMode, boolean shared,
			List<StopExport> stops, String myNote, Instant createdAt, Instant updatedAt) {
	}

	private final DateRepository dates;

	DateExportContributor(DateRepository dates) {
		this.dates = dates;
	}

	@Override
	public String section() {
		return "dates";
	}

	@Override
	public Object export(UUID userId) {
		List<DateRow> rows = this.dates.findExportableFor(userId);
		List<UUID> ids = rows.stream().map(DateRow::id).toList();
		var stops = this.dates.stopsOf(ids);
		var notes = this.dates.notesOf(ids);
		return rows.stream().map(d -> {
			List<StopPlace> places = stops.getOrDefault(d.id(), List.of());
			List<StopExport> stopExports = new ArrayList<>();
			for (int i = 0; i < places.size(); i++) {
				StopPlace p = places.get(i);
				stopExports.add(new StopExport(i, p.id(), p.provider(), p.providerId(), p.name(), p.lat(), p.lon(),
						p.category().name(), p.address()));
			}
			String myNote = notes.getOrDefault(d.id(), List.of())
				.stream()
				.filter(n -> n.author().id().equals(userId))
				.map(Note::body)
				.findFirst()
				.orElse(null);
			return new DateExport(d.id(), d.title(), d.startsAt(), d.status().name(), d.travelMode().name(), d.shared(),
					List.copyOf(stopExports), myNote, d.createdAt(), d.updatedAt());
		}).toList();
	}

}
