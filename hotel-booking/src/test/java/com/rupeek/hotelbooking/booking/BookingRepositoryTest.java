package com.rupeek.hotelbooking.booking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import com.rupeek.hotelbooking.common.persistence.JpaAuditingConfig;
import com.rupeek.hotelbooking.domain.common.BookingStatus;
import com.rupeek.hotelbooking.domain.common.Money;

@DataJpaTest
@Import(JpaAuditingConfig.class)
class BookingRepositoryTest {

	private static final UUID ROOM_TYPE_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
	private static final UUID OTHER_ROOM_TYPE_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");

	private static final LocalDate REQUESTED_CHECK_IN = LocalDate.of(2026, 1, 12);
	private static final LocalDate REQUESTED_CHECK_OUT = LocalDate.of(2026, 1, 14);

	@Autowired
	private BookingRepository bookingRepository;

	@Test
	void shouldReturnOnlyOverlappingBookingsUsingExclusiveCheckOut() {
		UUID overlapping = persistBooking(ROOM_TYPE_ID, LocalDate.of(2026, 1, 10), LocalDate.of(2026, 1, 13),
				BookingStatus.CONFIRMED).getId();
		// Starts on the requested check-out date — no overlap.
		persistBooking(ROOM_TYPE_ID, REQUESTED_CHECK_OUT, LocalDate.of(2026, 1, 16), BookingStatus.CONFIRMED);
		// Ends on the requested check-in date — no overlap.
		persistBooking(ROOM_TYPE_ID, LocalDate.of(2026, 1, 1), REQUESTED_CHECK_IN, BookingStatus.CONFIRMED);

		List<UUID> found = ids(findOverlapping(ROOM_TYPE_ID));

		assertEquals(List.of(overlapping), found);
	}

	@Test
	void shouldExcludeNonInventoryConsumingStatuses() {
		UUID pendingPayment = persistBooking(ROOM_TYPE_ID, LocalDate.of(2026, 1, 11), LocalDate.of(2026, 1, 13),
				BookingStatus.PENDING_PAYMENT).getId();
		persistBooking(ROOM_TYPE_ID, LocalDate.of(2026, 1, 11), LocalDate.of(2026, 1, 13), BookingStatus.CANCELLED);
		persistBooking(ROOM_TYPE_ID, LocalDate.of(2026, 1, 11), LocalDate.of(2026, 1, 13),
				BookingStatus.PAYMENT_FAILED);

		List<UUID> found = ids(findOverlapping(ROOM_TYPE_ID));

		assertEquals(List.of(pendingPayment), found);
	}

	@Test
	void shouldIgnoreBookingsForOtherRoomTypes() {
		UUID expected = persistBooking(ROOM_TYPE_ID, LocalDate.of(2026, 1, 11), LocalDate.of(2026, 1, 13),
				BookingStatus.CONFIRMED).getId();
		persistBooking(OTHER_ROOM_TYPE_ID, LocalDate.of(2026, 1, 11), LocalDate.of(2026, 1, 13),
				BookingStatus.CONFIRMED);

		List<UUID> found = ids(findOverlapping(ROOM_TYPE_ID));

		assertEquals(List.of(expected), found);
	}

	@Test
	void shouldTreatBackToBackBookingsAsNonOverlapping() {
		persistBooking(ROOM_TYPE_ID, REQUESTED_CHECK_IN, REQUESTED_CHECK_OUT, BookingStatus.CONFIRMED);

		List<Booking> found = bookingRepository.findOverlappingInventoryBookings(ROOM_TYPE_ID,
				LocalDate.of(2026, 1, 10), REQUESTED_CHECK_IN);

		assertTrue(found.isEmpty());
	}

	private List<Booking> findOverlapping(UUID roomTypeId) {
		return bookingRepository.findOverlappingInventoryBookings(roomTypeId, REQUESTED_CHECK_IN,
				REQUESTED_CHECK_OUT);
	}

	private static List<UUID> ids(List<Booking> bookings) {
		return bookings.stream().map(Booking::getId).toList();
	}

	private Booking persistBooking(UUID roomTypeId, LocalDate checkIn, LocalDate checkOut, BookingStatus status) {
		Booking booking = new Booking(roomTypeId, checkIn, checkOut, 1, 2, Money.of(new BigDecimal("1000.00")));
		switch (status) {
			case CONFIRMED -> booking.confirm();
			case PAYMENT_FAILED -> booking.markPaymentFailed();
			case CANCELLED -> booking.cancel();
			case PENDING_PAYMENT -> {
			}
		}
		return bookingRepository.saveAndFlush(booking);
	}
}
