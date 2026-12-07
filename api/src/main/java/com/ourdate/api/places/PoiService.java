package com.ourdate.api.places;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.ourdate.api.places.provider.BoundingBox;
import com.ourdate.api.places.provider.LatLon;
import com.ourdate.api.places.provider.PlaceCategory;
import com.ourdate.api.places.provider.PlaceRef;
import com.ourdate.api.places.provider.PoiProvider;
import com.ourdate.api.places.provider.PoiSources;
import com.ourdate.api.places.provider.ProviderException;
import com.ourdate.api.places.provider.ProviderPlace;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;

/**
 * POIs for the visible map, cached per (category, tile). The world is cut into fixed
 * {@value #TILE_DEGREES}° tiles; a request covers the tiles its box touches, and the tiles not in
 * the cache are fetched with one provider query over their bounding box, split and cached
 * individually. Panning therefore only fetches the newly visible strip, and every user looking at
 * the same area shares the cache.
 */
@Service
public class PoiService {

	private static final Logger log = LoggerFactory.getLogger(PoiService.class);

	/** Tile edge, about 2.2 km of latitude. */
	static final double TILE_DEGREES = 0.02;

	/** Larger areas get {@code area_too_large} (roughly zoom 13 and out on a phone). */
	static final int MAX_TILES = 25;

	static final int PROVIDER_LIMIT = 1000;

	static final int RESULT_LIMIT = 500;

	record TileKey(PlaceCategory category, int x, int y) {

		BoundingBox box() {
			return new BoundingBox(clampLat(this.y * TILE_DEGREES), clampLon(this.x * TILE_DEGREES),
					clampLat((this.y + 1) * TILE_DEGREES), clampLon((this.x + 1) * TILE_DEGREES));
		}

		static TileKey of(PlaceCategory category, LatLon point) {
			return new TileKey(category, index(point.lon()), index(point.lat()));
		}

	}

	/** POIs inside the box, and whether more exist than were returned. */
	public record PoiResult(List<ProviderPlace> pois, boolean truncated) {
	}

	private final PoiSources sources;

	private final Cache cache;

	private final Cache failures;

	PoiService(PoiProvider provider, CacheManager caches) {
		this(new PoiSources(provider, null), caches);
	}

	@Autowired
	public PoiService(PoiSources sources, CacheManager caches) {
		this.sources = sources;
		this.cache = Objects.requireNonNull(caches.getCache(PlacesCacheConfig.POIS));
		this.failures = Objects.requireNonNull(caches.getCache(PlacesCacheConfig.POI_FAILURES));
	}

	/**
	 * @throws com.ourdate.api.error.ApiException {@code area_too_large}, {@code unsupported_category}
	 * or {@code places_unavailable}
	 */
	public PoiResult findPois(BoundingBox box, PlaceCategory category) {
		return findPois(box, category, false);
	}

	/**
	 * @param googleMap the caller shows a Google map, so Google places may be returned
	 * @throws com.ourdate.api.error.ApiException {@code area_too_large}, {@code unsupported_category}
	 * or {@code places_unavailable}
	 */
	public PoiResult findPois(BoundingBox box, PlaceCategory category, boolean googleMap) {
		if (category == PlaceCategory.OTHER) {
			throw PlaceErrors.unsupportedCategory();
		}
		int minX = index(box.west());
		int maxX = index(box.east());
		int minY = index(box.south());
		int maxY = index(box.north());
		if ((long) (maxX - minX + 1) * (maxY - minY + 1) > MAX_TILES) {
			throw PlaceErrors.areaTooLarge();
		}
		if (googleMap && this.sources.googleMap() != null) {
			log.debug("POIs {} for the Google map: uncached query over {}", category, box);
			return fresh(this.sources.googleMap(), box, category);
		}

		Map<TileKey, List<ProviderPlace>> tiles = new LinkedHashMap<>();
		List<TileKey> missing = new ArrayList<>();
		for (int x = minX; x <= maxX; x++) {
			for (int y = minY; y <= maxY; y++) {
				TileKey key = new TileKey(category, x, y);
				@SuppressWarnings("unchecked")
				List<ProviderPlace> cached = this.cache.get(key, List.class);
				if (cached == null) {
					missing.add(key);
				}
				else {
					tiles.put(key, cached);
				}
			}
		}
		log.debug("POIs {}{}: {} tiles from the cache, {} to fetch", category,
				googleMap ? " for the Google map (Google off)" : "", tiles.size(), missing.size());
		if (!missing.isEmpty()) {
			tiles.putAll(fetch(category, missing));
		}

		Map<PlaceRef, ProviderPlace> inBox = new LinkedHashMap<>();
		tiles.values()
			.stream()
			.flatMap(List::stream)
			.filter(p -> box.contains(p.location()))
			.forEach(p -> inBox.putIfAbsent(p.ref(), p));
		List<ProviderPlace> all = List.copyOf(inBox.values());
		return all.size() > RESULT_LIMIT ? new PoiResult(all.subList(0, RESULT_LIMIT), true)
				: new PoiResult(all, false);
	}

	/** One uncached provider query over the box. */
	private PoiResult fresh(PoiProvider chain, BoundingBox box, PlaceCategory category) {
		List<ProviderPlace> found;
		try {
			found = chain.findPois(box, category, PROVIDER_LIMIT);
		}
		catch (ProviderException ex) {
			log.warn("POI provider failed for {} {}: {}", category, box, ex.reason());
			throw PlaceErrors.placesUnavailable();
		}
		Map<PlaceRef, ProviderPlace> inBox = new LinkedHashMap<>();
		found.stream().filter(p -> box.contains(p.location())).forEach(p -> inBox.putIfAbsent(p.ref(), p));
		List<ProviderPlace> all = List.copyOf(inBox.values());
		return all.size() > RESULT_LIMIT ? new PoiResult(all.subList(0, RESULT_LIMIT), true)
				: new PoiResult(all, false);
	}

	/** One provider query over the missing tiles' bounding box, cached per tile. */
	private Map<TileKey, List<ProviderPlace>> fetch(PlaceCategory category, List<TileKey> missing) {
		BoundingBox union = new BoundingBox(
				missing.stream().mapToDouble(k -> k.box().south()).min().orElseThrow(),
				missing.stream().mapToDouble(k -> k.box().west()).min().orElseThrow(),
				missing.stream().mapToDouble(k -> k.box().north()).max().orElseThrow(),
				missing.stream().mapToDouble(k -> k.box().east()).max().orElseThrow());
		if (missing.stream().anyMatch(key -> this.failures.get(key) != null)) {
			// The provider failed for these tiles a moment ago: answer the same without another call.
			throw PlaceErrors.placesUnavailable();
		}
		List<ProviderPlace> found;
		try {
			found = this.sources.osmMap().findPois(union, category, PROVIDER_LIMIT);
		}
		catch (ProviderException ex) {
			log.warn("POI provider failed for {} {}: {}", category, union, ex.reason());
			missing.forEach(key -> this.failures.put(key, Boolean.TRUE));
			throw PlaceErrors.placesUnavailable();
		}
		Map<TileKey, List<ProviderPlace>> byTile = new LinkedHashMap<>();
		missing.forEach(key -> byTile.put(key, new ArrayList<>()));
		for (ProviderPlace place : found) {
			List<ProviderPlace> tile = byTile.get(TileKey.of(category, place.location()));
			if (tile != null) {
				tile.add(place);
			}
		}
		byTile.forEach((key, places) -> this.cache.put(key, List.copyOf(places)));
		return byTile;
	}

	static int index(double degrees) {
		return (int) Math.floor(degrees / TILE_DEGREES);
	}

	private static double clampLat(double lat) {
		return Math.max(-90, Math.min(90, lat));
	}

	private static double clampLon(double lon) {
		return Math.max(-180, Math.min(180, lon));
	}

}
