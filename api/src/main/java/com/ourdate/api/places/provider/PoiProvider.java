package com.ourdate.api.places.provider;

import java.util.List;

/** Named points of interest of one category inside a box. */
public interface PoiProvider {

	/**
	 * @param category never {@link PlaceCategory#OTHER}
	 * @param limit the maximum number of results; more may exist
	 * @throws ProviderException if the provider fails
	 */
	List<ProviderPlace> findPois(BoundingBox box, PlaceCategory category, int limit);

}
