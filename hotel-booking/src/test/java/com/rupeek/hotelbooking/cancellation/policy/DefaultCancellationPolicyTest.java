package com.rupeek.hotelbooking.cancellation.policy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.rupeek.hotelbooking.booking.Booking;
import com.rupeek.hotelbooking.domain.common.BookingStatus;
import com.rupeek.hotelbooking.domain.common.Money;

class DefaultCancellationPolicyTest {

	private static final UUID ROOM_TYPE_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
	private static final LocalDate CHECK_IN = LocalDate.of(2026, 1, 10);
	private static final Money PAID = Money.of(new BigDecimal("6000.00"));

	private static CancellationPolicy policyAt(String instant) {
		return new DefaultCancellationPolicy(Clock.fixed(Instant.parse(instant), ZoneOffset.UTC));
	}

	private static Booking booking(BookingStatus status) {
		Booking booking = new Booking(ROOM_TYPE_ID, CHECK_IN, CHECK_IN.plusDays(3), 2, 3,
				Money.of(new BigDecimal("1000.00")));
		switch (status) {
			case CONFIRMED -> booking.confirm();
			case PAYMENT_FAILED -> booking.markPaymentFailed();
			case CANCELLED -> booking.cancel();
			case PENDING_PAYMENT -> {
			}
		}
		return booking;
	}

	@Test
	void pendingPaymentRefundsNothing() {
		assertEquals(Money.zero(), policyAt("2026-01-05T10:00:00Z")
				.refundFor(booking(BookingStatus.PENDING_PAYMENT), Money.zero()));
	}

	@Test
	void confirmedBookingCancelledMoreThan24HoursBeforeCheckInIsRefundedInFull() {
		assertEquals(PAID, policyAt("2026-01-05T10:00:00Z")
				.refundFor(booking(BookingStatus.CONFIRMED), PAID));
	}

	@Test
	void confirmedBookingCancelledWithin24HoursIsNotRefunded() {
		assertEquals(Money.zero(), policyAt("2026-01-09T23:00:00Z")
				.refundFor(booking(BookingStatus.CONFIRMED), PAID));
	}

	@Test
	void exactlyTwentyFourHoursBeforeCheckInIsNotRefunded() {
		// Check-in starts at 2026-01-10T00:00, so the free-cancellation window closes at 2026-01-09T00:00.
		assertEquals(Money.zero(), policyAt("2026-01-09T00:00:00Z")
				.refundFor(booking(BookingStatus.CONFIRMED), PAID));
	}

	@Test
	void oneSecondBeforeTheBoundaryIsRefundedInFull() {
		assertEquals(PAID, policyAt("2026-01-08T23:59:59Z")
				.refundFor(booking(BookingStatus.CONFIRMED), PAID));
	}

	@Test
	void paymentFailedBookingCannotBeCancelled() {
		assertThrows(IllegalStateException.class, () -> policyAt("2026-01-05T10:00:00Z")
				.refundFor(booking(BookingStatus.PAYMENT_FAILED), Money.zero()));
	}

	@Test
	void cancelledBookingCannotBeCancelledAgain() {
		assertThrows(IllegalStateException.class, () -> policyAt("2026-01-05T10:00:00Z")
				.refundFor(booking(BookingStatus.CANCELLED), PAID));
	}
}
