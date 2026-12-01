package com.ourdate.api.couple;

import java.util.UUID;

import com.ourdate.api.user.UserDeletionListener;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Account deletion leaves the couple first, with the normal leave rules (docs/plan-auth.md), before
 * any other cleanup and while the user's rows still exist.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class CoupleAccountDeletionListener implements UserDeletionListener {

	private final CoupleService couples;

	CoupleAccountDeletionListener(CoupleService couples) {
		this.couples = couples;
	}

	@Override
	public void beforeUserDeleted(UUID userId) {
		this.couples.leaveBeforeAccountDeletion(userId);
	}

}
