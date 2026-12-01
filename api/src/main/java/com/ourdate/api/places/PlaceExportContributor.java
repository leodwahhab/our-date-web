package com.ourdate.api.places;

import java.time.Instant;
import java.util.UUID;

import com.ourdate.api.export.ExportContributor;
import com.ourdate.api.places.PlaceRepository.FlaggedPlace;
import com.ourdate.api.places.provider.ProviderPlace;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** The {@code places} section of the data export: the user's own favorite / want-to-go flags. */
@Component
@Order(100)
class PlaceExportContributor implements ExportContributor {

	record PlaceFlagExport(UUID placeId, String provider, String providerId, String name, double lat, double lon,
			String category, String address, boolean favorite, Instant favoritedAt, boolean wantToGo,
			Instant wantToGoAt) {

		static PlaceFlagExport of(FlaggedPlace row) {
			ProviderPlace s = row.place().snapshot();
			return new PlaceFlagExport(row.place().id(), s.ref().provider(), s.ref().providerId(), s.name(),
					s.location().lat(), s.location().lon(), s.category().name(), s.address(), row.flags().favorite(),
					row.flags().favoritedAt(), row.flags().wantToGo(), row.flags().wantToGoAt());
		}

	}

	private final PlaceRepository places;

	PlaceExportContributor(PlaceRepository places) {
		this.places = places;
	}

	@Override
	public String section() {
		return "places";
	}

	@Override
	public Object export(UUID userId) {
		return this.places.findFlagsOfUser(userId).stream().map(PlaceFlagExport::of).toList();
	}

}
