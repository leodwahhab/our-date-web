package com.ourdate.api.places;

import java.util.List;

import com.ourdate.api.places.PoiService.PoiResult;
import com.ourdate.api.places.provider.BoundingBox;
import com.ourdate.api.places.provider.LatLon;
import com.ourdate.api.places.provider.PlaceCategory;
import com.ourdate.api.places.provider.PlaceSearchProvider;
import com.ourdate.api.places.provider.ProviderException;
import com.ourdate.api.places.provider.ProviderPlace;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Finding places at the provider: search (autocomplete) and POIs for the visible map. Nothing is
 * stored; a place becomes ours only when someone interacts with it ({@code POST /api/places}).
 * Privacy: callers send the visible map area, never the user's own location.
 */
@RestController
public class DiscoveryController {

	private static final Logger log = LoggerFactory.getLogger(DiscoveryController.class);

	static final int SEARCH_LIMIT = 8;

	@Schema(description = "A place as the map provider describes it. Not stored until someone interacts "
			+ "with it; send it to upsertPlace to get our place id.")
	public record ProviderPlaceResponse(@NotNull @Schema(example = "osm") String provider,
			@NotNull @Schema(example = "N2576273169") String providerId, @NotNull String name, @NotNull double lat,
			@NotNull double lon, @NotNull PlaceCategory category,
			@Schema(description = "One line, e.g. \"Avenida Paulista, 1499, São Paulo\". Absent if unknown.") String address) {

		static ProviderPlaceResponse of(ProviderPlace place) {
			return new ProviderPlaceResponse(place.ref().provider(), place.ref().providerId(), place.name(),
					place.location().lat(), place.location().lon(), place.category(), place.address());
		}

	}

	public record PlaceSearchResponse(@NotNull List<ProviderPlaceResponse> results) {
	}

	public record PoiListResponse(@NotNull List<ProviderPlaceResponse> pois,
			@NotNull @Schema(description = "More places exist here than were returned; zoom in to see them.") boolean truncated) {
	}

	private final PlaceSearchProvider search;

	private final PoiService pois;

	public DiscoveryController(PlaceSearchProvider search, PoiService pois) {
		this.search = search;
		this.pois = pois;
	}

	@GetMapping("/api/places/search")
	@Operation(operationId = "searchPlaces", summary = "Search places by name or address (autocomplete)")
	@ApiResponse(responseCode = "200", description = "Up to 8 results, best first")
	@ApiResponse(responseCode = "400", description = "Bad parameters")
	@ApiResponse(responseCode = "503", description = "places_unavailable: the search service failed")
	public PlaceSearchResponse searchPlaces(@RequestParam @Size(min = 2, max = 200) String q,
			@Parameter(description = "Centre of the visible map, to rank nearby results first") @RequestParam(
					required = false) @DecimalMin("-90") @DecimalMax("90") Double lat,
			@Parameter(description = "Centre of the visible map") @RequestParam(
					required = false) @DecimalMin("-180") @DecimalMax("180") Double lon) {
		LatLon bias = lat != null && lon != null ? new LatLon(lat, lon) : null;
		try {
			return new PlaceSearchResponse(this.search.search(q.strip(), bias, SEARCH_LIMIT)
				.stream()
				.map(ProviderPlaceResponse::of)
				.toList());
		}
		catch (ProviderException ex) {
			log.warn("Place search failed: {}", ex.getMessage());
			throw PlaceErrors.placesUnavailable();
		}
	}

	@GetMapping("/api/places/pois")
	@Operation(operationId = "listPois", summary = "Places of one category inside the visible map area")
	@ApiResponse(responseCode = "200", description = "Up to 500 places")
	@ApiResponse(responseCode = "400", description = "invalid_area or unsupported_category (OTHER)")
	@ApiResponse(responseCode = "422", description = "area_too_large: zoom in")
	@ApiResponse(responseCode = "503", description = "places_unavailable: the POI service failed")
	public PoiListResponse listPois(@RequestParam @DecimalMin("-90") @DecimalMax("90") double south,
			@RequestParam @DecimalMin("-180") @DecimalMax("180") double west,
			@RequestParam @DecimalMin("-90") @DecimalMax("90") double north,
			@RequestParam @DecimalMin("-180") @DecimalMax("180") double east, @RequestParam PlaceCategory category) {
		BoundingBox box;
		try {
			box = new BoundingBox(south, west, north, east);
		}
		catch (IllegalArgumentException ex) {
			throw PlaceErrors.invalidArea();
		}
		PoiResult result = this.pois.findPois(box, category);
		return new PoiListResponse(result.pois().stream().map(ProviderPlaceResponse::of).toList(), result.truncated());
	}

}
