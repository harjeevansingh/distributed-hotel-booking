package com.rupeek.hotelbooking.domain.common;

/**
 * Lifecycle status of a booking.
 */
public enum BookingStatus {
	PENDING_PAYMENT,
	CONFIRMED,
	PAYMENT_FAILED,
	CANCELLED
}
