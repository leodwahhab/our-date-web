package com.ourdate.api.places;

import java.time.Duration;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * In-memory (Caffeine) caches for provider answers, so we stay within the free services'
 * fair-use limits. Per instance; nothing personal is cached (keys are map tiles and provider ids).
 */
@Configuration(proxyBeanMethods = false)
@EnableCaching
public class PlacesCacheConfig {

	/** POIs per (category, map tile). See {@link PoiService}. */
	public static final String POIS = "pois";

	/** Tiles whose provider query just failed, so a flaky provider isn't hit again right away. */
	public static final String POI_FAILURES = "poiFailures";

	/** Provider details per place ref. */
	public static final String PLACE_DETAILS = "placeDetails";

	@Bean
	CacheManager cacheManager(@Value("${ourdate.places.poi-cache-ttl:1h}") Duration poiTtl) {
		CaffeineCacheManager manager = new CaffeineCacheManager();
		manager.registerCustomCache(POIS, Caffeine.newBuilder().expireAfterWrite(poiTtl).maximumSize(20_000).build());
		manager.registerCustomCache(POI_FAILURES,
				Caffeine.newBuilder().expireAfterWrite(Duration.ofMinutes(1)).maximumSize(20_000).build());
		manager.registerCustomCache(PLACE_DETAILS,
				Caffeine.newBuilder().expireAfterWrite(poiTtl).maximumSize(5_000).build());
		return manager;
	}

}
