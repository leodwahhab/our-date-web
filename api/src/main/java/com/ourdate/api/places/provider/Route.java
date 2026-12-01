package com.ourdate.api.places.provider;

import java.util.List;

/**
 * A route through ordered points.
 *
 * @param path the line to draw, in order
 */
public record Route(TravelMode mode, double distanceMeters, double durationSeconds, List<LatLon> path) {

}
