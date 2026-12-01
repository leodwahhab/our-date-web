package com.ourdate.api.places.provider;

/**
 * A rectangle in WGS84 degrees ({@code south <= north}, {@code west <= east}; boxes crossing the
 * antimeridian are not supported).
 */
public record BoundingBox(double south, double west, double north, double east) {

	public BoundingBox {
		if (!(south >= -90 && north <= 90 && west >= -180 && east <= 180 && south <= north && west <= east)) {
			throw new IllegalArgumentException("Invalid bounding box: " + south + "," + west + "," + north + "," + east);
		}
	}

	public boolean contains(LatLon point) {
		return point.lat() >= this.south && point.lat() <= this.north && point.lon() >= this.west
				&& point.lon() <= this.east;
	}

	public LatLon center() {
		return new LatLon((this.south + this.north) / 2, (this.west + this.east) / 2);
	}

}
