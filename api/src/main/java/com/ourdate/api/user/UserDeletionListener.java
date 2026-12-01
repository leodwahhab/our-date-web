package com.ourdate.api.user;

import java.util.UUID;

/**
 * Extension point for account deletion. Implement it as a bean in a feature package to clean up
 * that feature's data for a user who deletes their account.
 *
 * <p>{@link AccountDeletionService} calls every listener, in {@code @Order} order, inside the
 * deletion transaction and <em>before</em> the {@code app_user} row is deleted, so the user and
 * all their rows still exist. Throwing aborts the deletion and rolls everything back; the user
 * sees an error and nothing is erased.
 *
 * <p>Expected listeners:
 * <ul>
 * <li>Couples: leave the couple first, with the same rules as a normal leave
 * ({@code docs/plan-couples.md}). Give it a high precedence, e.g.
 * {@code @Order(Ordered.HIGHEST_PRECEDENCE)}, so it runs before other cleanups.</li>
 * <li>Any feature whose user-owned rows are not removed by {@code ON DELETE CASCADE} from
 * {@code app_user(id)}. Prefer the cascade for plain ownership; use a listener when rows
 * must be moved, anonymized, or removed from someone else's view.</li>
 * </ul>
 */
public interface UserDeletionListener {

	void beforeUserDeleted(UUID userId);

}
