package com.rupeek.hotelbooking.cancellation.policy;

import com.rupeek.hotelbooking.booking.Booking;
import com.rupeek.hotelbooking.domain.common.Money;

/**
 * Decides how much a cancelled booking is refunded.
 *
 * <p>Pluggable: the booking flow depends only on this interface, so the commercial
 * policy can be replaced without touching cancellation itself.
 */
public interface CancellationPolicy {

	/**
	 * The refund owed if the booking may be cancelled now.
	 *
	 * @param booking     the booking being cancelled
	 * @param paidAmount  what was actually paid — zero when the booking never reached payment
	 * @return the refund amount, possibly zero
	 * @throws IllegalStateException if the booking's current status cannot be cancelled
	 */
	Money refundFor(Booking booking, Money paidAmount);
}
