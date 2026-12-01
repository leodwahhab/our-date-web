package com.ourdate.api.places.provider;

/** A WGS84 coordinate. */
public record LatLon(double lat, double lon) {

	public LatLon {
		if (!(lat >= -90 && lat <= 90) || !(lon >= -180 && lon <= 180)) {
			throw new IllegalArgumentException("Coordinate out of range: " + lat + "," + lon);
		}
	}

}
