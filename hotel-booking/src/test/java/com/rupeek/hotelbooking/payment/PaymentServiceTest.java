package com.rupeek.hotelbooking.payment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.rupeek.hotelbooking.booking.Booking;
import com.rupeek.hotelbooking.booking.BookingRepository;
import com.rupeek.hotelbooking.booking.exception.BookingNotFoundException;
import com.rupeek.hotelbooking.domain.common.BookingStatus;
import com.rupeek.hotelbooking.domain.common.Money;
import com.rupeek.hotelbooking.domain.common.PaymentMethod;
import com.rupeek.hotelbooking.domain.common.PaymentStatus;
import com.rupeek.hotelbooking.payment.dto.CreatePaymentRequest;
import com.rupeek.hotelbooking.payment.processor.PaymentProcessor;
import com.rupeek.hotelbooking.payment.processor.PaymentProcessorRegistry;
import com.rupeek.hotelbooking.payment.processor.PaymentResult;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

	private static final UUID BOOKING_ID = UUID.fromString("55555555-5555-5555-5555-555555555555");
	private static final UUID ROOM_TYPE_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");

	private static final LocalDate CHECK_IN = LocalDate.of(2026, 1, 10);
	private static final LocalDate CHECK_OUT = LocalDate.of(2026, 1, 13);

	@Mock
	private BookingRepository bookingRepository;

	@Mock
	private PaymentRepository paymentRepository;

	@Mock
	private PaymentProcessorRegistry processorRegistry;

	@Mock
	private PaymentProcessor processor;

	private PaymentService paymentService;

	@BeforeEach
	void setUp() {
		paymentService = new PaymentService(bookingRepository, paymentRepository, processorRegistry);
	}

	private static Booking pendingBooking() {
		Booking booking = new Booking(ROOM_TYPE_ID, CHECK_IN, CHECK_OUT, 2, 3, Money.of(new BigDecimal("1000.00")));
		ReflectionTestUtils.setField(booking, "id", BOOKING_ID);
		return booking;
	}

	private static CreatePaymentRequest request(PaymentMethod method) {
		return new CreatePaymentRequest(BOOKING_ID, method);
	}

	@Test
	void shouldConfirmBookingAndSucceedPaymentOnProcessorSuccess() {
		Booking booking = pendingBooking();
		when(bookingRepository.findByIdForUpdate(BOOKING_ID)).thenReturn(Optional.of(booking));
		when(paymentRepository.existsByBookingId(BOOKING_ID)).thenReturn(false);
		when(processorRegistry.resolve(PaymentMethod.CARD)).thenReturn(processor);
		when(processor.process(BOOKING_ID, booking.getTotalAmount()))
				.thenReturn(PaymentResult.success("CARD-ref"));
		when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));

		Payment payment = paymentService.processPayment(request(PaymentMethod.CARD));

		assertEquals(PaymentStatus.SUCCESS, payment.getStatus());
		assertEquals("CARD-ref", payment.getGatewayReference());
		assertEquals(BookingStatus.CONFIRMED, booking.getStatus());
		verify(paymentRepository).save(payment);
	}

	@Test
	void shouldFailPaymentAndBookingOnProcessorFailure() {
		Booking booking = pendingBooking();
		when(bookingRepository.findByIdForUpdate(BOOKING_ID)).thenReturn(Optional.of(booking));
		when(paymentRepository.existsByBookingId(BOOKING_ID)).thenReturn(false);
		when(processorRegistry.resolve(PaymentMethod.UPI)).thenReturn(processor);
		when(processor.process(BOOKING_ID, booking.getTotalAmount())).thenReturn(PaymentResult.failure());
		when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));

		Payment payment = paymentService.processPayment(request(PaymentMethod.UPI));

		assertEquals(PaymentStatus.FAILED, payment.getStatus());
		assertNull(payment.getGatewayReference());
		assertEquals(BookingStatus.PAYMENT_FAILED, booking.getStatus());
	}

	@Test
	void shouldTakeTheAmountFromTheBookingNeverFromTheRequest() {
		Booking booking = pendingBooking();
		when(bookingRepository.findByIdForUpdate(BOOKING_ID)).thenReturn(Optional.of(booking));
		when(paymentRepository.existsByBookingId(BOOKING_ID)).thenReturn(false);
		when(processorRegistry.resolve(PaymentMethod.WALLET)).thenReturn(processor);
		when(processor.process(BOOKING_ID, booking.getTotalAmount()))
				.thenReturn(PaymentResult.success("WALLET-ref"));
		when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));

		Payment payment = paymentService.processPayment(request(PaymentMethod.WALLET));

		// 1000.00 x 2 rooms x 3 nights, straight off the booking.
		assertEquals(Money.of(new BigDecimal("6000.00")), payment.getAmount());
		assertEquals(booking.getTotalAmount(), payment.getAmount());
		verify(processor).process(BOOKING_ID, booking.getTotalAmount());
	}

	@Test
	void shouldResolveTheProcessorForTheRequestedMethod() {
		Booking booking = pendingBooking();
		when(bookingRepository.findByIdForUpdate(BOOKING_ID)).thenReturn(Optional.of(booking));
		when(paymentRepository.existsByBookingId(BOOKING_ID)).thenReturn(false);
		when(processorRegistry.resolve(PaymentMethod.UPI)).thenReturn(processor);
		when(processor.process(any(), any())).thenReturn(PaymentResult.success("UPI-ref"));
		when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));

		paymentService.processPayment(request(PaymentMethod.UPI));

		verify(processorRegistry).resolve(PaymentMethod.UPI);
	}

	@Test
	void shouldRejectPaymentForAMissingBooking() {
		when(bookingRepository.findByIdForUpdate(BOOKING_ID)).thenReturn(Optional.empty());

		assertThrows(BookingNotFoundException.class, () -> paymentService.processPayment(request(PaymentMethod.CARD)));

		verifyNoInteractions(processorRegistry, processor);
		verify(paymentRepository, never()).save(any(Payment.class));
	}

	@Test
	void shouldRejectPaymentForANonPendingBooking() {
		Booking confirmed = pendingBooking();
		confirmed.confirm();
		when(bookingRepository.findByIdForUpdate(BOOKING_ID)).thenReturn(Optional.of(confirmed));

		assertThrows(IllegalStateException.class, () -> paymentService.processPayment(request(PaymentMethod.CARD)));

		verifyNoInteractions(processorRegistry, processor);
		verify(paymentRepository, never()).save(any(Payment.class));
	}

	@Test
	void shouldRejectASecondPaymentForTheSameBooking() {
		Booking booking = pendingBooking();
		when(bookingRepository.findByIdForUpdate(BOOKING_ID)).thenReturn(Optional.of(booking));
		when(paymentRepository.existsByBookingId(BOOKING_ID)).thenReturn(true);

		assertThrows(IllegalStateException.class, () -> paymentService.processPayment(request(PaymentMethod.CARD)));

		verifyNoInteractions(processorRegistry, processor);
		verify(paymentRepository, never()).save(any(Payment.class));
	}

	@Test
	void shouldLoadTheBookingThroughTheWriteLockFinder() {
		Booking booking = pendingBooking();
		when(bookingRepository.findByIdForUpdate(BOOKING_ID)).thenReturn(Optional.of(booking));
		when(paymentRepository.existsByBookingId(BOOKING_ID)).thenReturn(false);
		when(processorRegistry.resolve(PaymentMethod.CARD)).thenReturn(processor);
		when(processor.process(any(), any())).thenReturn(PaymentResult.success("CARD-ref"));
		when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));

		paymentService.processPayment(request(PaymentMethod.CARD));

		verify(bookingRepository).findByIdForUpdate(BOOKING_ID);
		verify(bookingRepository, never()).findById(any());
	}

	@Test
	void shouldInformTheProcessorBeforeSettlingThePayment() {
		Booking booking = pendingBooking();
		when(bookingRepository.findByIdForUpdate(BOOKING_ID)).thenReturn(Optional.of(booking));
		when(paymentRepository.existsByBookingId(BOOKING_ID)).thenReturn(false);
		when(processorRegistry.resolve(PaymentMethod.CARD)).thenReturn(processor);
		when(processor.process(BOOKING_ID, booking.getTotalAmount())).thenReturn(PaymentResult.failure());
		when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));

		Payment payment = paymentService.processPayment(request(PaymentMethod.CARD));

		assertEquals(PaymentStatus.FAILED, payment.getStatus());
		assertEquals(BookingStatus.PAYMENT_FAILED, booking.getStatus());
		verify(processor).process(BOOKING_ID, booking.getTotalAmount());
	}
}
