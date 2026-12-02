package com.ourdate.api.auth;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.stereotype.Component;

/**
 * Slows password guessing: after {@link #MAX_FAILURES} failed sign-ins for one email, that email
 * is locked for {@link #WINDOW} after the last failure. In memory, so per API instance and reset
 * on restart; enough for one free Render instance.
 */
@Component
public class LoginThrottle {

	static final int MAX_FAILURES = 10;

	static final Duration WINDOW = Duration.ofMinutes(15);

	private final Cache<String, AtomicInteger> failures;

	public LoginThrottle() {
		this(Caffeine.newBuilder().expireAfterWrite(WINDOW).maximumSize(100_000).build());
	}

	LoginThrottle(Cache<String, AtomicInteger> failures) {
		this.failures = failures;
	}

	public boolean isLocked(String email) {
		AtomicInteger count = this.failures.getIfPresent(email);
		return count != null && count.get() >= MAX_FAILURES;
	}

	public void recordFailure(String email) {
		AtomicInteger count = this.failures.get(email, key -> new AtomicInteger());
		count.incrementAndGet();
		// Re-put to restart the expiry window from this failure.
		this.failures.put(email, count);
	}

	public void recordSuccess(String email) {
		this.failures.invalidate(email);
	}

}
