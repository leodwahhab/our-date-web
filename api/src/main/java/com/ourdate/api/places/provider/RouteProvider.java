package com.ourdate.api.places.provider;

import java.util.List;
import java.util.Set;

/** Routes through ordered points (no reordering). */
public interface RouteProvider {

	/** The modes {@link #route} accepts. Never changes at runtime. */
	Set<TravelMode> supportedModes();

	/**
	 * @param points 2 or more points, visited in order
	 * @throws IllegalArgumentException if the mode is not in {@link #supportedModes()}
	 * @throws NoRouteException if the points can't be connected in this mode
	 * @throws ProviderException if the provider fails
	 */
	Route route(List<LatLon> points, TravelMode mode);

}
