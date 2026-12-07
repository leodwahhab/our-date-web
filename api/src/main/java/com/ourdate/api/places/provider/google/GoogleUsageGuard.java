package com.ourdate.api.places.provider.google;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.EnumMap;
import java.util.Map;

import com.ourdate.api.places.provider.ProviderException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Daily request budgets per billed Google product, so a bug or a busy day can't run up a bill.
 * Counted in memory per instance and reset at midnight UTC; Google's own quota caps (set in the
 * Cloud console) are the hard limit behind it. A spent budget is a {@link ProviderException}, so
 * POIs fall back to the free providers.
 *
 * <p>
 * Logs: every call at DEBUG with today's count, a WARN the first time a budget is spent each day,
 * and at the first call of a new day an INFO summary of the previous day (calls made and refused
 * per product), to compare with the Google bill.
 */
public class GoogleUsageGuard {

	private static final Logger log = LoggerFactory.getLogger(GoogleUsageGuard.class);

	/** The billed products we call. */
	public enum Sku {

		NEARBY_SEARCH, PLACE_DETAILS, PLACE_PHOTO

	}

	private final Map<Sku, Integer> limits;

	private final Clock clock;

	private final Map<Sku, Integer> used = new EnumMap<>(Sku.class);

	private final Map<Sku, Integer> refused = new EnumMap<>(Sku.class);

	private LocalDate day;

	public GoogleUsageGuard(Map<Sku, Integer> limits, Clock clock) {
		this.limits = new EnumMap<>(Sku.class);
		this.limits.putAll(limits);
		this.clock = clock;
	}

	/**
	 * Counts one request.
	 * @throws ProviderException if today's budget for the product is spent
	 */
	public synchronized void acquire(Sku sku) {
		LocalDate today = LocalDate.now(this.clock.withZone(ZoneOffset.UTC));
		if (!today.equals(this.day)) {
			if (this.day != null && !(this.used.isEmpty() && this.refused.isEmpty())) {
				log.info("Google Places usage on {} (UTC): calls {}, refused over budget {}", this.day, this.used,
						this.refused);
			}
			this.day = today;
			this.used.clear();
			this.refused.clear();
		}
		int count = this.used.getOrDefault(sku, 0);
		int limit = this.limits.getOrDefault(sku, Integer.MAX_VALUE);
		if (count >= limit) {
			int refusedToday = this.refused.merge(sku, 1, Integer::sum);
			if (refusedToday == 1) {
				log.warn("Google {} daily budget spent ({} calls); refusing more until midnight UTC", sku, limit);
			}
			throw new ProviderException("Daily Google budget spent for " + sku);
		}
		this.used.put(sku, count + 1);
		log.debug("Google {} call {}/{} today", sku, count + 1, limit == Integer.MAX_VALUE ? "unlimited" : limit);
	}

}
