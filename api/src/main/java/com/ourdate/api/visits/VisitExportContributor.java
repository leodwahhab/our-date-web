package com.ourdate.api.visits;

import java.time.Instant;
import java.util.UUID;

import com.ourdate.api.export.ExportContributor;
import com.ourdate.api.visits.VisitRepository.VisibleVisit;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * The {@code visits} section of the data export: only the user's own visits (with their ratings
 * and notes), never the partner's, even joint ones.
 */
@Component
@Order(110)
class VisitExportContributor implements ExportContributor {

	record VisitExport(UUID id, UUID placeId, String provider, String providerId, String placeName, double lat,
			double lon, String category, String address, String visitedOn, boolean withPartner, Integer rating,
			String note, UUID dateId, Instant createdAt, Instant updatedAt) {

		static VisitExport of(VisibleVisit row) {
			var v = row.visit();
			var p = row.place();
			return new VisitExport(v.id(), p.id(), p.provider(), p.providerId(), p.name(), p.lat(), p.lon(),
					p.category().name(), p.address(), v.visitedOn() == null ? null : v.visitedOn().toString(),
					v.withPartner(), v.rating(), v.note(), v.dateId(), v.createdAt(), v.updatedAt());
		}

	}

	private final VisitRepository visits;

	VisitExportContributor(VisitRepository visits) {
		this.visits = visits;
	}

	@Override
	public String section() {
		return "visits";
	}

	@Override
	public Object export(UUID userId) {
		return this.visits.findOwnedBy(userId).stream().map(VisitExport::of).toList();
	}

}
