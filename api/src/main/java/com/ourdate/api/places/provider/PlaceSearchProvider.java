package com.ourdate.api.places.provider;

import java.util.List;

/** Free-text place search, used for autocomplete. */
public interface PlaceSearchProvider {

	/**
	 * @param query what the user typed (at least 2 characters)
	 * @param bias where results should preferably be (the centre of the visible map), or
	 * {@code null}
	 * @param limit the maximum number of results
	 * @throws ProviderException if the provider fails
	 */
	List<ProviderPlace> search(String query, LatLon bias, int limit);

}
