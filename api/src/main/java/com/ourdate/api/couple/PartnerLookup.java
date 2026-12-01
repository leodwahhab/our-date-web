package com.ourdate.api.couple;

import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Who is whose partner, for other features (places, visits, dates) deciding what a user may see.
 * Inject it rather than querying the couple tables directly. For set-based SQL (e.g. "my places
 * plus my partner's favorites") join {@code couple_member} to itself instead:
 *
 * <pre>{@code
 * SELECT p.user_id FROM couple_member m
 * JOIN couple_member p ON p.couple_id = m.couple_id AND p.user_id <> m.user_id
 * WHERE m.user_id = :me
 * }</pre>
 *
 * A couple only exists while both people are in it, so there are no former partners to filter out.
 */
@Component
public class PartnerLookup {

	private final CoupleRepository couples;

	PartnerLookup(CoupleRepository couples) {
		this.couples = couples;
	}

	/** The user's partner, or empty if they are solo or nobody has joined their couple yet. */
	@Transactional(readOnly = true)
	public Optional<UUID> partnerOf(UUID userId) {
		return this.couples.findPartnerOf(userId);
	}

	/** The user's couple (possibly with only them in it), or empty if they are solo. */
	@Transactional(readOnly = true)
	public Optional<UUID> coupleIdOf(UUID userId) {
		return this.couples.findCoupleIdOf(userId);
	}

	/** True if {@code a} and {@code b} are two different people in the same couple. */
	@Transactional(readOnly = true)
	public boolean arePartners(UUID a, UUID b) {
		return !a.equals(b) && this.couples.findPartnerOf(a).filter(b::equals).isPresent();
	}

}
