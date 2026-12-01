package com.ourdate.api.dates;

import java.util.UUID;

import com.ourdate.api.couple.CoupleLeaveListener;
import com.ourdate.api.dates.DateRepository.DateRow;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Leaving a couple (docs/plan-dates.md): each person keeps a personal copy of every shared date,
 * with the same plan, status and stops but only their own note (the partner's notes are not
 * copied). Visits that confirming the date created for that person now point at their copy. The
 * originals are deleted with the couple right after the listeners run.
 *
 * <p>
 * When the leaving user is deleting their account, only the remaining partner gets a copy.
 */
@Component
@Order(100)
class DateLeaveListener implements CoupleLeaveListener {

	private final DateRepository dates;

	DateLeaveListener(DateRepository dates) {
		this.dates = dates;
	}

	@Override
	public void beforeCoupleDissolved(CoupleDissolution dissolution) {
		var keepers = dissolution.memberIds()
			.stream()
			.filter(id -> dissolution.reason() != CoupleDissolution.Reason.ACCOUNT_DELETED
					|| !id.equals(dissolution.leavingUserId()))
			.toList();
		for (DateRow date : this.dates.findOfCouple(dissolution.coupleId())) {
			for (UUID member : keepers) {
				this.dates.copyForMember(date.id(), UUID.randomUUID(), member);
			}
		}
	}

}
