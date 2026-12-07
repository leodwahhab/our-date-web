package com.ourdate.api.places.provider.google;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;

import com.ourdate.api.places.provider.ProviderException;
import com.ourdate.api.places.provider.google.GoogleUsageGuard.Sku;
import org.junit.jupiter.api.Test;

class GoogleUsageGuardTest {

	static class MutableClock extends Clock {

		Instant now = Instant.parse("2026-12-05T23:59:00Z");

		@Override
		public ZoneOffset getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(java.time.ZoneId zone) {
			return this;
		}

		@Override
		public Instant instant() {
			return this.now;
		}

	}

	MutableClock clock = new MutableClock();

	GoogleUsageGuard guard = new GoogleUsageGuard(Map.of(Sku.NEARBY_SEARCH, 2, Sku.PLACE_DETAILS, 0), clock);

	@Test
	void stopsAtTheDailyBudgetPerProduct() {
		guard.acquire(Sku.NEARBY_SEARCH);
		guard.acquire(Sku.NEARBY_SEARCH);

		assertThatThrownBy(() -> guard.acquire(Sku.NEARBY_SEARCH)).isInstanceOf(ProviderException.class)
			.hasMessageContaining("NEARBY_SEARCH");
		assertThatThrownBy(() -> guard.acquire(Sku.PLACE_DETAILS)).isInstanceOf(ProviderException.class);
		assertThatCode(() -> guard.acquire(Sku.PLACE_PHOTO)).doesNotThrowAnyException();
	}

	@Test
	void resetsAtMidnightUtc() {
		guard.acquire(Sku.NEARBY_SEARCH);
		guard.acquire(Sku.NEARBY_SEARCH);

		clock.now = Instant.parse("2026-12-06T00:00:01Z");

		assertThatCode(() -> guard.acquire(Sku.NEARBY_SEARCH)).doesNotThrowAnyException();
	}

}
