package com.ourdate.api.places;

import java.util.List;
import java.util.UUID;

import com.ourdate.api.places.PlaceRepository.Flags;
import com.ourdate.api.places.PlaceRepository.Place;
import com.ourdate.api.places.PlaceService.MarkerView;
import com.ourdate.api.places.PlaceService.MarkersView;
import com.ourdate.api.places.PlaceService.Partner;
import com.ourdate.api.places.PlaceService.PlaceView;
import com.ourdate.api.places.provider.LatLon;
import com.ourdate.api.places.provider.PlaceCategory;
import com.ourdate.api.places.provider.PlaceRef;
import com.ourdate.api.places.provider.ProviderPlace;
import com.ourdate.api.user.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Our places: lazy creation from a provider place, the caller's favorite / want-to-go flags, and
 * the map markers (the caller's and the partner's flagged places).
 */
@RestController
public class PlaceController {

	@Schema(description = "One of our places (created the first time someone interacted with it)")
	public record PlaceResponse(@NotNull UUID id, @NotNull String provider, @NotNull String providerId,
			@NotNull String name, @NotNull double lat, @NotNull double lon, @NotNull PlaceCategory category,
			String address) {

		static PlaceResponse of(Place place) {
			ProviderPlace s = place.snapshot();
			return new PlaceResponse(place.id(), s.ref().provider(), s.ref().providerId(), s.name(),
					s.location().lat(), s.location().lon(), s.category(), s.address());
		}

	}

	public record PlaceFlagsResponse(@NotNull boolean favorite, @NotNull boolean wantToGo) {

		static PlaceFlagsResponse of(Flags flags) {
			return new PlaceFlagsResponse(flags.favorite(), flags.wantToGo());
		}

	}

	public record PlacePartnerResponse(@NotNull UUID id, @NotNull String displayName,
			@Schema(description = "Profile photo. Absent: show initials.") String avatarUrl) {

		static PlacePartnerResponse of(Partner partner) {
			return partner == null ? null
					: new PlacePartnerResponse(partner.id(), partner.displayName(), partner.avatarUrl());
		}

	}

	public record PartnerPlaceFlagsResponse(@NotNull PlacePartnerResponse partner, @NotNull boolean favorite,
			@NotNull boolean wantToGo) {
	}

	public record PlaceDetailResponse(@NotNull PlaceResponse place, @NotNull PlaceFlagsResponse mine,
			@Schema(description = "The partner's flags on this place. Absent when the caller is solo.") PartnerPlaceFlagsResponse partner) {

		static PlaceDetailResponse of(PlaceView view) {
			return new PlaceDetailResponse(PlaceResponse.of(view.place()), PlaceFlagsResponse.of(view.mine()),
					view.partner() == null ? null
							: new PartnerPlaceFlagsResponse(PlacePartnerResponse.of(view.partner()),
									view.partnerFlags().favorite(), view.partnerFlags().wantToGo()));
		}

	}

	public record UpsertPlaceRequest(
			@NotNull @Pattern(regexp = "[a-z][a-z0-9_-]{1,31}") @Schema(example = "osm") String provider,
			@NotNull @Pattern(regexp = "[A-Za-z0-9_:.\\-]{1,128}") @Schema(example = "N2576273169") String providerId,
			@NotNull @NotBlank @Size(max = 300) String name,
			@NotNull @DecimalMin("-90") @DecimalMax("90") Double lat,
			@NotNull @DecimalMin("-180") @DecimalMax("180") Double lon, @NotNull PlaceCategory category,
			@Size(max = 500) String address) {

		ProviderPlace toSnapshot() {
			return new ProviderPlace(new PlaceRef(this.provider, this.providerId), this.name.strip(),
					new LatLon(this.lat, this.lon), this.category,
					this.address == null || this.address.isBlank() ? null : this.address.strip());
		}

	}

	@Schema(description = "Omitted flags stay as they are")
	public record SetPlaceFlagsRequest(Boolean favorite, Boolean wantToGo) {
	}

	public record MapMarkerResponse(@NotNull PlaceResponse place, @NotNull PlaceFlagsResponse mine,
			@NotNull @Schema(description = "The partner's flags; both false when solo") PlaceFlagsResponse partner) {

		static MapMarkerResponse of(MarkerView marker) {
			return new MapMarkerResponse(PlaceResponse.of(marker.place()), PlaceFlagsResponse.of(marker.mine()),
					PlaceFlagsResponse.of(marker.partner()));
		}

	}

	public record MapMarkersResponse(
			@NotNull @Schema(description = "Places the caller or the partner marked as favorite or want-to-go") List<MapMarkerResponse> places,
			@Schema(description = "Absent when the caller is solo") PlacePartnerResponse partner) {

		static MapMarkersResponse of(MarkersView view) {
			return new MapMarkersResponse(view.places().stream().map(MapMarkerResponse::of).toList(),
					PlacePartnerResponse.of(view.partner()));
		}

	}

	private final PlaceService places;

	public PlaceController(PlaceService places) {
		this.places = places;
	}

	@PostMapping("/api/places")
	@Operation(operationId = "upsertPlace", summary = "Get our place for a provider place, creating it on first use",
			description = "Send a search or POI result as is. Idempotent: the same provider ref always "
					+ "returns the same place id.")
	@ApiResponse(responseCode = "200", description = "Our place")
	@ApiResponse(responseCode = "400", description = "Bad request")
	public PlaceResponse upsertPlace(CurrentUser user, @Valid @RequestBody UpsertPlaceRequest request) {
		return PlaceResponse.of(this.places.upsert(request.toSnapshot()));
	}

	@GetMapping("/api/places/{id}")
	@Operation(operationId = "getPlace", summary = "A place with my flags and my partner's")
	@ApiResponse(responseCode = "200", description = "The place")
	@ApiResponse(responseCode = "404", description = "place_not_found")
	public PlaceDetailResponse getPlace(CurrentUser user, @PathVariable UUID id) {
		return PlaceDetailResponse.of(this.places.get(user.id(), id));
	}

	@PutMapping("/api/places/{id}/flags")
	@Operation(operationId = "setMyPlaceFlags", summary = "Set my favorite and/or want-to-go flag on a place")
	@ApiResponse(responseCode = "200", description = "The place with the updated flags")
	@ApiResponse(responseCode = "404", description = "place_not_found")
	public PlaceDetailResponse setMyPlaceFlags(CurrentUser user, @PathVariable UUID id,
			@Valid @RequestBody SetPlaceFlagsRequest request) {
		return PlaceDetailResponse.of(this.places.setFlags(user.id(), id, request.favorite(), request.wantToGo()));
	}

	@GetMapping("/api/markers")
	@Operation(operationId = "listMyMarkers",
			summary = "My and my partner's favorite and want-to-go places, for the map")
	@ApiResponse(responseCode = "200", description = "Marked places, by name")
	public MapMarkersResponse listMyMarkers(CurrentUser user) {
		return MapMarkersResponse.of(this.places.markers(user.id()));
	}

}
