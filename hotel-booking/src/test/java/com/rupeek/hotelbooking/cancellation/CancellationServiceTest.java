package com.rupeek.hotelbooking.cancellation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.rupeek.hotelbooking.booking.Booking;
import com.rupeek.hotelbooking.booking.BookingRepository;
import com.rupeek.hotelbooking.booking.exception.BookingNotFoundException;
import com.rupeek.hotelbooking.cancellation.dto.CancellationResponse;
import com.rupeek.hotelbooking.cancellation.policy.DefaultCancellationPolicy;
import com.rupeek.hotelbooking.cancellation.refund.RefundProcessor;
import com.rupeek.hotelbooking.cancellation.refund.RefundResult;
import com.rupeek.hotelbooking.domain.common.BookingStatus;
import com.rupeek.hotelbooking.domain.common.Money;
import com.rupeek.hotelbooking.domain.common.PaymentMethod;
import com.rupeek.hotelbooking.payment.Payment;
import com.rupeek.hotelbooking.payment.PaymentRepository;

@ExtendWith(MockitoExtension.class)
class CancellationServiceTest {

	private static final UUID BOOKING_ID = UUID.fromString("55555555-5555-5555-5555-555555555555");
	private static final UUID ROOM_TYPE_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
	private static final UUID PAYMENT_ID = UUID.fromString("66666666-6666-6666-6666-666666666666");

	private static final LocalDate CHECK_IN = LocalDate.of(2026, 1, 10);
	private static final LocalDate CHECK_OUT = LocalDate.of(2026, 1, 13);

	/** More than 24 hours before check-in. */
	private static final String BEFORE_THE_WINDOW = "2026-01-05T10:00:00Z";
	/** Inside the 24 hours before check-in. */
	private static final String INSIDE_THE_WINDOW = "2026-01-09T23:00:00Z";

	@Mock
	private BookingRepository bookingRepository;

	@Mock
	private PaymentRepository paymentRepository;

	@Mock
	private RefundProcessor refundProcessor;

	private CancellationService serviceAt(String instant) {
		return new CancellationService(bookingRepository, paymentRepository,
				new DefaultCancellationPolicy(Clock.fixed(Instant.parse(instant), ZoneOffset.UTC)), refundProcessor);
	}

	private static Booking booking(BookingStatus status) {
		Booking booking = new Booking(ROOM_TYPE_ID, CHECK_IN, CHECK_OUT, 2, 3, Money.of(new BigDecimal("1000.00")));
		ReflectionTestUtils.setField(booking, "id", BOOKING_ID);
		switch (status) {
			case CONFIRMED -> booking.confirm();
			case PAYMENT_FAILED -> booking.markPaymentFailed();
			case CANCELLED -> booking.cancel();
			case PENDING_PAYMENT -> {
			}
		}
		return booking;
	}

	private static Payment successfulPayment(String amount) {
		Payment payment = new Payment(BOOKING_ID, Money.of(new BigDecimal(amount)), PaymentMethod.CARD);
		payment.markSucceeded("CARD-ref");
		ReflectionTestUtils.setField(payment, "id", PAYMENT_ID);
		return payment;
	}

	private void givenSavedEntities() {
		when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));
		when(bookingRepository.save(any(Booking.class))).thenAnswer(invocation -> invocation.getArgument(0));
	}

	@Test
	void pendingPaymentBookingIsCancelledWithoutRefundOrPaymentLookup() {
		Booking booking = booking(BookingStatus.PENDING_PAYMENT);
		when(bookingRepository.findByIdForUpdate(BOOKING_ID)).thenReturn(Optional.of(booking));
		when(bookingRepository.save(any(Booking.class))).thenAnswer(invocation -> invocation.getArgument(0));

		CancellationResponse response = serviceAt(BEFORE_THE_WINDOW).cancelBooking(BOOKING_ID);

		assertEquals(BookingStatus.CANCELLED, response.status());
		assertEquals(Money.zero(), response.refundAmount());
		assertNull(response.refundReference());
		assertEquals(BookingStatus.CANCELLED, booking.getStatus());
		verifyNoInteractions(paymentRepository, refundProcessor);
	}

	@Test
	void confirmedBookingOutsideTheWindowIsCancelledWithAFullRefund() {
		Booking booking = booking(BookingStatus.CONFIRMED);
		Payment payment = successfulPayment("6000.00");
		when(bookingRepository.findByIdForUpdate(BOOKING_ID)).thenReturn(Optional.of(booking));
		when(paymentRepository.findByBookingId(BOOKING_ID)).thenReturn(Optional.of(payment));
		when(refundProcessor.refund(payment, payment.getAmount())).thenReturn(RefundResult.success("REFUND-1"));
		givenSavedEntities();

		CancellationResponse response = serviceAt(BEFORE_THE_WINDOW).cancelBooking(BOOKING_ID);

		assertEquals(BookingStatus.CANCELLED, response.status());
		assertEquals(Money.of(new BigDecimal("6000.00")), response.refundAmount());
		assertEquals("REFUND-1", response.refundReference());
		assertEquals(BookingStatus.CANCELLED, booking.getStatus());
		assertEquals(Money.of(new BigDecimal("6000.00")), payment.getRefundedAmount());
		assertEquals("REFUND-1", payment.getRefundReference());
		verify(refundProcessor).refund(payment, payment.getAmount());
	}

	@Test
	void confirmedBookingInsideTheWindowIsCancelledWithoutRefund() {
		Booking booking = booking(BookingStatus.CONFIRMED);
		Payment payment = successfulPayment("6000.00");
		when(bookingRepository.findByIdForUpdate(BOOKING_ID)).thenReturn(Optional.of(booking));
		when(paymentRepository.findByBookingId(BOOKING_ID)).thenReturn(Optional.of(payment));
		when(bookingRepository.save(any(Booking.class))).thenAnswer(invocation -> invocation.getArgument(0));

		CancellationResponse response = serviceAt(INSIDE_THE_WINDOW).cancelBooking(BOOKING_ID);

		assertEquals(Money.zero(), response.refundAmount());
		assertNull(response.refundReference());
		assertEquals(BookingStatus.CANCELLED, booking.getStatus());
		assertNull(payment.getRefundedAmount());
		verifyNoInteractions(refundProcessor);
		verify(paymentRepository, never()).save(any(Payment.class));
	}

	@Test
	void refundIsCalculatedFromThePaymentAmountNotTheBookingTotal() {
		Booking booking = booking(BookingStatus.CONFIRMED);
		// The booking's own total is 6000.00; the payment only ever took 5000.00.
		Payment payment = successfulPayment("5000.00");
		when(bookingRepository.findByIdForUpdate(BOOKING_ID)).thenReturn(Optional.of(booking));
		when(paymentRepository.findByBookingId(BOOKING_ID)).thenReturn(Optional.of(payment));
		when(refundProcessor.refund(payment, Money.of(new BigDecimal("5000.00"))))
				.thenReturn(RefundResult.success("REFUND-2"));
		givenSavedEntities();

		CancellationResponse response = serviceAt(BEFORE_THE_WINDOW).cancelBooking(BOOKING_ID);

		assertEquals(Money.of(new BigDecimal("5000.00")), response.refundAmount());
	}

	@Test
	void failedRefundLeavesTheBookingConfirmedAndUncancelled() {
		Booking booking = booking(BookingStatus.CONFIRMED);
		Payment payment = successfulPayment("6000.00");
		when(bookingRepository.findByIdForUpdate(BOOKING_ID)).thenReturn(Optional.of(booking));
		when(paymentRepository.findByBookingId(BOOKING_ID)).thenReturn(Optional.of(payment));
		when(refundProcessor.refund(any(), any())).thenReturn(RefundResult.failure());

		IllegalStateException exception = assertThrows(IllegalStateException.class,
				() -> serviceAt(BEFORE_THE_WINDOW).cancelBooking(BOOKING_ID));

		assertTrue(exception.getMessage().contains("Refund failed"));
		assertEquals(BookingStatus.CONFIRMED, booking.getStatus());
		assertNull(payment.getRefundedAmount());
		verify(paymentRepository, never()).save(any(Payment.class));
		verify(bookingRepository, never()).save(any(Booking.class));
	}

	@Test
	void alreadyCancelledBookingIsRejected() {
		when(bookingRepository.findByIdForUpdate(BOOKING_ID)).thenReturn(Optional.of(booking(BookingStatus.CANCELLED)));

		assertThrows(IllegalStateException.class, () -> serviceAt(BEFORE_THE_WINDOW).cancelBooking(BOOKING_ID));

		verifyNoInteractions(paymentRepository, refundProcessor);
	}

	@Test
	void paymentFailedBookingIsRejected() {
		when(bookingRepository.findByIdForUpdate(BOOKING_ID))
				.thenReturn(Optional.of(booking(BookingStatus.PAYMENT_FAILED)));

		assertThrows(IllegalStateException.class, () -> serviceAt(BEFORE_THE_WINDOW).cancelBooking(BOOKING_ID));

		verifyNoInteractions(paymentRepository, refundProcessor);
	}

	@Test
	void confirmedBookingWithoutAPaymentIsRejected() {
		when(bookingRepository.findByIdForUpdate(BOOKING_ID)).thenReturn(Optional.of(booking(BookingStatus.CONFIRMED)));
		when(paymentRepository.findByBookingId(BOOKING_ID)).thenReturn(Optional.empty());

		assertThrows(IllegalStateException.class, () -> serviceAt(BEFORE_THE_WINDOW).cancelBooking(BOOKING_ID));

		verifyNoInteractions(refundProcessor);
	}

	@Test
	void missingBookingIsRejected() {
		when(bookingRepository.findByIdForUpdate(BOOKING_ID)).thenReturn(Optional.empty());

		assertThrows(BookingNotFoundException.class, () -> serviceAt(BEFORE_THE_WINDOW).cancelBooking(BOOKING_ID));

		verifyNoInteractions(paymentRepository, refundProcessor);
	}

	@Test
	void shouldLoadTheBookingThroughTheWriteLockFinder() {
		Booking booking = booking(BookingStatus.PENDING_PAYMENT);
		when(bookingRepository.findByIdForUpdate(BOOKING_ID)).thenReturn(Optional.of(booking));
		when(bookingRepository.save(any(Booking.class))).thenAnswer(invocation -> invocation.getArgument(0));

		serviceAt(BEFORE_THE_WINDOW).cancelBooking(BOOKING_ID);

		verify(bookingRepository).findByIdForUpdate(BOOKING_ID);
		verify(bookingRepository, never()).findById(any());
	}
}
