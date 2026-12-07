package com.ourdate.api.places;

import java.util.List;

import com.ourdate.api.places.PoiService.PoiResult;
import com.ourdate.api.places.provider.BoundingBox;
import com.ourdate.api.places.PlaceInfoService.PlaceInfo;
import com.ourdate.api.places.provider.LatLon;
import com.ourdate.api.places.provider.PlaceCategory;
import com.ourdate.api.places.provider.PlaceRef;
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
import jakarta.validation.constraints.Pattern;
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

	@Schema(description = "Which map the caller shows. Google places are only returned to the Google map.")
	public enum Basemap {

		OSM, GOOGLE

	}

	@Schema(description = "Credit for a photo. Show it next to the photo, linked when a uri is given.")
	public record PhotoAuthorResponse(@NotNull String displayName, String uri) {
	}

	public record PlacePhotoResponse(
			@NotNull @Schema(description = "Short-lived image URL: use it now, don't store it.") String url,
			@NotNull List<PhotoAuthorResponse> authors) {
	}

	@Schema(description = "Live details from the provider, for the place sheet. Every field but provider is absent when unknown.")
	public record PlaceInfoResponse(
			@NotNull @Schema(description = "Where the data comes from, for attribution", example = "google") String provider,
			@Schema(description = "Average user rating, 1 to 5") Double rating,
			@Schema(description = "How many ratings") Integer ratingCount, String website, String phone,
			@Schema(description = "Opening hours as the provider writes them") String openingHours,
			PlacePhotoResponse photo) {

		static PlaceInfoResponse of(PlaceInfo info) {
			PlacePhotoResponse photo = info.photo() == null ? null
					: new PlacePhotoResponse(info.photo().url(), info.photo()
						.authors()
						.stream()
						.map(a -> new PhotoAuthorResponse(a.displayName(), a.uri()))
						.toList());
			return new PlaceInfoResponse(info.provider(), info.rating(), info.ratingCount(), info.website(),
					info.phone(), info.openingHours(), photo);
		}

	}

	private final PlaceSearchProvider search;

	private final PoiService pois;

	private final PlaceInfoService info;

	public DiscoveryController(PlaceSearchProvider search, PoiService pois, PlaceInfoService info) {
		this.search = search;
		this.pois = pois;
		this.info = info;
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
			log.warn("Place search failed: {}", ex.reason());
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
			@RequestParam @DecimalMin("-180") @DecimalMax("180") double east, @RequestParam PlaceCategory category,
			@Parameter(description = "The map the caller shows (default OSM)") @RequestParam(
					defaultValue = "OSM") Basemap basemap) {
		BoundingBox box;
		try {
			box = new BoundingBox(south, west, north, east);
		}
		catch (IllegalArgumentException ex) {
			throw PlaceErrors.invalidArea();
		}
		PoiResult result = this.pois.findPois(box, category, basemap == Basemap.GOOGLE);
		return new PoiListResponse(result.pois().stream().map(ProviderPlaceResponse::of).toList(), result.truncated());
	}

	@GetMapping("/api/places/info")
	@Operation(operationId = "getPlaceInfo",
			summary = "Rating, a photo, website, phone and hours of a provider place, looked up live",
			description = "Call it when someone opens a place, not for every marker: Google charges per call.")
	@ApiResponse(responseCode = "200", description = "What the provider knows")
	@ApiResponse(responseCode = "400", description = "Bad parameters")
	@ApiResponse(responseCode = "404", description = "place_not_found: the provider doesn't know this place")
	@ApiResponse(responseCode = "503", description = "places_unavailable: the provider failed or its daily budget is spent")
	public PlaceInfoResponse getPlaceInfo(
			@RequestParam @Pattern(regexp = "[a-z][a-z0-9_-]{1,31}") @Parameter(example = "google") String provider,
			@RequestParam @Pattern(regexp = "[A-Za-z0-9_:.\\-]{1,128}") @Parameter(
					example = "ChIJN1t_tDeuEmsRUsoyG83frY4") String providerId) {
		return PlaceInfoResponse.of(this.info.find(new PlaceRef(provider, providerId)));
	}

}
