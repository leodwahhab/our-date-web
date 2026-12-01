package com.ourdate.api.couple;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Extension point for leaving a couple. Implement it as a bean in a feature package whose data
 * must change when a couple ends (docs/plan-couples.md, "Leaving"):
 * <ul>
 * <li>Dates (couple-owned): copy each date into a personal copy for every member in
 * {@link CoupleDissolution#memberIds()} (skip the leaving user when the reason is
 * {@link CoupleDissolution.Reason#ACCOUNT_DELETED}), dropping notes written by the other person.
 * Rows that reference {@code couple(id)} with {@code ON DELETE CASCADE} are deleted right after the
 * listeners run.</li>
 * <li>Visits and notes (user-owned): usually nothing to do, because visibility is computed from the
 * current couple ({@link PartnerLookup}) and the couple is gone afterwards. Remove or rewrite rows
 * only if a feature stored the partner's data on your rows.</li>
 * </ul>
 *
 * <p>{@link CoupleService} calls every listener, in {@code @Order} order, inside the leave
 * transaction, after locking the couple and <em>before</em> deleting it, so the couple, both
 * memberships and all couple-owned rows still exist. Throwing aborts the leave (or the account
 * deletion) and rolls everything back.
 */
public interface CoupleLeaveListener {

	void beforeCoupleDissolved(CoupleDissolution dissolution);

	/**
	 * A couple about to end. When one person leaves, the whole couple is dissolved: the other member
	 * becomes solo too, so nothing is inherited by a future partner.
	 *
	 * @param coupleId the couple being deleted
	 * @param leavingUserId who left (or deleted their account)
	 * @param memberIds every member, including the leaving user: one or two people
	 * @param reason why the couple ends
	 */
	record CoupleDissolution(UUID coupleId, UUID leavingUserId, List<UUID> memberIds, Reason reason) {

		public enum Reason {

			/** "Leave our couple" in the app. */
			LEFT,

			/** The leaving user is deleting their account; their own rows are erased afterwards. */
			ACCOUNT_DELETED

		}

		public CoupleDissolution {
			memberIds = List.copyOf(memberIds);
		}

		/** The other member, who stays in the app as a solo user. Empty if nobody had joined. */
		public Optional<UUID> remainingUserId() {
			return this.memberIds.stream().filter(id -> !id.equals(this.leavingUserId)).findFirst();
		}

	}

}
