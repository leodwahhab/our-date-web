/**
 * Provider seams for maps data: search ({@link com.ourdate.api.places.provider.PlaceSearchProvider}),
 * POIs ({@link com.ourdate.api.places.provider.PoiProvider}), details
 * ({@link com.ourdate.api.places.provider.PlaceDetailsProvider}) and routes
 * ({@link com.ourdate.api.places.provider.RouteProvider}). Only types from this package cross the
 * seam; provider wire formats stay inside each implementation (e.g. {@code provider.osm}). To swap
 * in another provider, add beans implementing these interfaces and drop the OSM ones.
 */
package com.ourdate.api.places.provider;
