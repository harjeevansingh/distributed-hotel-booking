package com.rupeek.hotelbooking.cancellation.policy;

import java.time.Clock;
import java.time.ZonedDateTime;

import org.springframework.stereotype.Component;

import com.rupeek.hotelbooking.booking.Booking;
import com.rupeek.hotelbooking.domain.common.Money;

/**
 * The default commercial rule: nothing is refunded before payment, a confirmed
 * booking is fully refunded when cancelled more than 24 hours before check-in, and
 * nothing inside that window.
 */
@Component
public class DefaultCancellationPolicy implements CancellationPolicy {

	private static final long FREE_CANCELLATION_HOURS = 24;

	private final Clock clock;

	public DefaultCancellationPolicy(Clock clock) {
		this.clock = clock;
	}

	@Override
	public Money refundFor(Booking booking, Money paidAmount) {
		return switch (booking.getStatus()) {
			case PENDING_PAYMENT -> Money.zero();
			case CONFIRMED -> isOutsideFreeCancellationWindow(booking) ? paidAmount : Money.zero();
			case PAYMENT_FAILED, CANCELLED -> throw new IllegalStateException(
					"Booking cannot be cancelled from status " + booking.getStatus());
		};
	}

	/** Uses the booking's own check-in day as the reference point, not the request time. */
	private boolean isOutsideFreeCancellationWindow(Booking booking) {
		ZonedDateTime checkIn = booking.getCheckInDate().atStartOfDay(clock.getZone());
		return ZonedDateTime.now(clock).isBefore(checkIn.minusHours(FREE_CANCELLATION_HOURS));
	}
}
