package com.rupeek.hotelbooking.domain.common;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class DomainEnumsTest {

	@Test
	void amenityShouldContainExpectedValues() {
		// No duplicates
		assertEquals(Amenity.values().length,
				java.util.Arrays.stream(Amenity.values()).distinct().count());

		assertArrayEquals(
				new Amenity[] {
					Amenity.WIFI,
					Amenity.SWIMMING_POOL,
					Amenity.PARKING,
					Amenity.RESTAURANT,
					Amenity.GYM,
					Amenity.AIR_CONDITIONING,
					Amenity.ROOM_SERVICE,
					Amenity.SPA,
					Amenity.BAR,
					Amenity.PET_FRIENDLY
				},
				Amenity.values());
	}

	@Test
	void bookingStatusShouldContainExpectedValues() {
		assertArrayEquals(
				new BookingStatus[] {
					BookingStatus.PENDING_PAYMENT,
					BookingStatus.CONFIRMED,
					BookingStatus.PAYMENT_FAILED,
					BookingStatus.CANCELLED
				},
				BookingStatus.values());
	}

	@Test
	void paymentStatusShouldContainExpectedValues() {
		assertArrayEquals(
				new PaymentStatus[] {
					PaymentStatus.INITIATED,
					PaymentStatus.SUCCESS,
					PaymentStatus.FAILED
				},
				PaymentStatus.values());
	}

	@Test
	void paymentMethodShouldContainExpectedValues() {
		assertArrayEquals(
				new PaymentMethod[] {
					PaymentMethod.CARD,
					PaymentMethod.UPI,
					PaymentMethod.WALLET
				},
				PaymentMethod.values());
	}
}
