package com.ourdate.api.places;

import java.util.List;

import com.ourdate.api.places.provider.LatLon;
import com.ourdate.api.places.provider.NoRouteException;
import com.ourdate.api.places.provider.ProviderException;
import com.ourdate.api.places.provider.Route;
import com.ourdate.api.places.provider.RouteProvider;
import com.ourdate.api.places.provider.TravelMode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Routes through ordered stops, for drawing a date's route on the map. */
@RestController
public class RouteController {

	private static final Logger log = LoggerFactory.getLogger(RouteController.class);

	public record RoutePoint(@NotNull @DecimalMin("-90") @DecimalMax("90") Double lat,
			@NotNull @DecimalMin("-180") @DecimalMax("180") Double lon) {
	}

	public record RouteRequest(
			@NotNull @Size(min = 2, max = 25) @Schema(description = "2 to 25 stops, in visiting order") List<@Valid @NotNull RoutePoint> points,
			@NotNull TravelMode mode) {
	}

	public record RouteResponse(@NotNull TravelMode mode, @NotNull double distanceMeters,
			@NotNull double durationSeconds,
			@NotNull @Schema(description = "The line to draw, in order") List<RoutePoint> path) {

		static RouteResponse of(Route route) {
			return new RouteResponse(route.mode(), route.distanceMeters(), route.durationSeconds(),
					route.path().stream().map(p -> new RoutePoint(p.lat(), p.lon())).toList());
		}

	}

	public record RouteModesResponse(
			@NotNull @Schema(description = "Modes getRoute accepts. TRANSIT only if the provider supports it.") List<TravelMode> modes) {
	}

	private final RouteProvider routes;

	public RouteController(RouteProvider routes) {
		this.routes = routes;
	}

	@GetMapping("/api/routes/modes")
	@Operation(operationId = "listRouteModes", summary = "Travel modes the route provider supports")
	@ApiResponse(responseCode = "200", description = "Supported modes")
	public RouteModesResponse listRouteModes() {
		return new RouteModesResponse(this.routes.supportedModes().stream().sorted().toList());
	}

	@PostMapping("/api/routes")
	@Operation(operationId = "getRoute", summary = "Route through ordered stops (no reordering)")
	@ApiResponse(responseCode = "200", description = "The route")
	@ApiResponse(responseCode = "400", description = "Bad request (fewer than 2 or more than 25 points)")
	@ApiResponse(responseCode = "422", description = "route_mode_unsupported or route_not_found")
	@ApiResponse(responseCode = "503", description = "places_unavailable: the routing service failed")
	public RouteResponse getRoute(@Valid @RequestBody RouteRequest request) {
		if (!this.routes.supportedModes().contains(request.mode())) {
			throw PlaceErrors.routeModeUnsupported();
		}
		List<LatLon> points = request.points().stream().map(p -> new LatLon(p.lat(), p.lon())).toList();
		try {
			return RouteResponse.of(this.routes.route(points, request.mode()));
		}
		catch (NoRouteException ex) {
			throw PlaceErrors.routeNotFound();
		}
		catch (ProviderException ex) {
			log.warn("Routing failed: {}", ex.getMessage());
			throw PlaceErrors.placesUnavailable();
		}
	}

}
