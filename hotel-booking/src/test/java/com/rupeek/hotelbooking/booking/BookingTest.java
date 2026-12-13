package com.rupeek.hotelbooking.booking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.rupeek.hotelbooking.domain.common.BookingStatus;
import com.rupeek.hotelbooking.domain.common.Money;

class BookingTest {

	private static final UUID ROOM_TYPE_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

	private static final LocalDate CHECK_IN = LocalDate.of(2026, 1, 10);
	private static final LocalDate CHECK_OUT = LocalDate.of(2026, 1, 13);

	private static Money price(String value) {
		return Money.of(new BigDecimal(value));
	}

	private static Booking booking() {
		return new Booking(ROOM_TYPE_ID, CHECK_IN, CHECK_OUT, 2, 3, price("1000.00"));
	}

	private static Booking confirmed() {
		Booking booking = booking();
		booking.confirm();
		return booking;
	}

	private static Booking paymentFailed() {
		Booking booking = booking();
		booking.markPaymentFailed();
		return booking;
	}

	private static Booking cancelled() {
		Booking booking = booking();
		booking.cancel();
		return booking;
	}

	// --- Creation -----------------------------------------------------------

	@Test
	void shouldCreateBookingWithCalculatedTotalAndPendingPaymentStatus() {
		Booking booking = booking();

		assertEquals(ROOM_TYPE_ID, booking.getRoomTypeId());
		assertEquals(CHECK_IN, booking.getCheckInDate());
		assertEquals(CHECK_OUT, booking.getCheckOutDate());
		assertEquals(2, booking.getNumberOfRooms());
		assertEquals(3, booking.getNumberOfGuests());
		assertEquals(price("1000.00"), booking.getPricePerNight());
		// 1000.00 x 2 rooms x 3 nights
		assertEquals(price("6000.00"), booking.getTotalAmount());
		assertEquals(BookingStatus.PENDING_PAYMENT, booking.getStatus());
	}

	@Test
	void shouldCalculateTotalForASingleNight() {
		Booking booking = new Booking(ROOM_TYPE_ID, CHECK_IN, CHECK_IN.plusDays(1), 1, 1, price("250.50"));

		assertEquals(price("250.50"), booking.getTotalAmount());
	}

	// --- Validation ---------------------------------------------------------

	@Test
	void shouldRejectNullRoomTypeId() {
		assertThrows(IllegalArgumentException.class,
				() -> new Booking(null, CHECK_IN, CHECK_OUT, 1, 1, price("1000.00")));
	}

	@Test
	void shouldRejectNullDates() {
		assertThrows(IllegalArgumentException.class,
				() -> new Booking(ROOM_TYPE_ID, null, CHECK_OUT, 1, 1, price("1000.00")));
		assertThrows(IllegalArgumentException.class,
				() -> new Booking(ROOM_TYPE_ID, CHECK_IN, null, 1, 1, price("1000.00")));
	}

	@Test
	void shouldRejectCheckInNotBeforeCheckOut() {
		assertThrows(IllegalArgumentException.class,
				() -> new Booking(ROOM_TYPE_ID, CHECK_IN, CHECK_IN, 1, 1, price("1000.00")));
		assertThrows(IllegalArgumentException.class,
				() -> new Booking(ROOM_TYPE_ID, CHECK_IN, CHECK_IN.minusDays(1), 1, 1, price("1000.00")));
	}

	@Test
	void shouldRejectNonPositiveRoomsAndGuests() {
		assertThrows(IllegalArgumentException.class,
				() -> new Booking(ROOM_TYPE_ID, CHECK_IN, CHECK_OUT, 0, 1, price("1000.00")));
		assertThrows(IllegalArgumentException.class,
				() -> new Booking(ROOM_TYPE_ID, CHECK_IN, CHECK_OUT, -1, 1, price("1000.00")));
		assertThrows(IllegalArgumentException.class,
				() -> new Booking(ROOM_TYPE_ID, CHECK_IN, CHECK_OUT, 1, 0, price("1000.00")));
		assertThrows(IllegalArgumentException.class,
				() -> new Booking(ROOM_TYPE_ID, CHECK_IN, CHECK_OUT, 1, -1, price("1000.00")));
	}

	@Test
	void shouldRejectNullPrice() {
		assertThrows(IllegalArgumentException.class,
				() -> new Booking(ROOM_TYPE_ID, CHECK_IN, CHECK_OUT, 1, 1, null));
	}

	// --- State transitions --------------------------------------------------

	@Test
	void shouldConfirmFromPendingPayment() {
		Booking booking = booking();
		booking.confirm();
		assertEquals(BookingStatus.CONFIRMED, booking.getStatus());
	}

	@Test
	void shouldMarkPaymentFailedFromPendingPayment() {
		Booking booking = booking();
		booking.markPaymentFailed();
		assertEquals(BookingStatus.PAYMENT_FAILED, booking.getStatus());
	}

	@Test
	void shouldCancelFromPendingPayment() {
		Booking booking = booking();
		booking.cancel();
		assertEquals(BookingStatus.CANCELLED, booking.getStatus());
	}

	@Test
	void shouldCancelFromConfirmed() {
		Booking booking = confirmed();
		booking.cancel();
		assertEquals(BookingStatus.CANCELLED, booking.getStatus());
	}

	@Test
	void shouldRejectConfirmFromNonPendingStates() {
		assertThrows(IllegalStateException.class, () -> confirmed().confirm());
		assertThrows(IllegalStateException.class, () -> paymentFailed().confirm());
		assertThrows(IllegalStateException.class, () -> cancelled().confirm());
	}

	@Test
	void shouldRejectMarkPaymentFailedFromNonPendingStates() {
		assertThrows(IllegalStateException.class, () -> confirmed().markPaymentFailed());
		assertThrows(IllegalStateException.class, () -> paymentFailed().markPaymentFailed());
		assertThrows(IllegalStateException.class, () -> cancelled().markPaymentFailed());
	}

	@Test
	void shouldRejectCancelFromTerminalStates() {
		assertThrows(IllegalStateException.class, () -> paymentFailed().cancel());
		assertThrows(IllegalStateException.class, () -> cancelled().cancel());
	}
}
