package com.ourdate.api.places.provider;

import java.util.Objects;

/**
 * The POI provider chain for each basemap. Google's terms allow its places only on a Google map,
 * so the OSM map never gets them.
 *
 * @param osmMap for the MapLibre/OpenStreetMap map
 * @param googleMap for the Google map, or {@code null} when Google is not configured
 */
public record PoiSources(PoiProvider osmMap, PoiProvider googleMap) {

	public PoiSources {
		Objects.requireNonNull(osmMap, "osmMap");
	}

	/** The chain for the basemap: the Google one when asked for and configured. */
	public PoiProvider forBasemap(boolean googleMap) {
		return googleMap && this.googleMap != null ? this.googleMap : this.osmMap;
	}

}
