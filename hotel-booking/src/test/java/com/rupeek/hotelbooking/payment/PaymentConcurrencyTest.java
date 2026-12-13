package com.rupeek.hotelbooking.payment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntConsumer;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import com.rupeek.hotelbooking.booking.Booking;
import com.rupeek.hotelbooking.booking.BookingRepository;
import com.rupeek.hotelbooking.domain.common.Money;
import com.rupeek.hotelbooking.domain.common.PaymentMethod;
import com.rupeek.hotelbooking.payment.dto.CreatePaymentRequest;
import com.rupeek.hotelbooking.payment.processor.CardPaymentProcessor;

/*
 * Runs outside a test transaction (no @Transactional and an in-memory database) so
 * each request is a real, separately committed transaction and the booking write
 * lock is genuinely exercised.
 */
@SpringBootTest(properties = {
		"spring.datasource.url=jdbc:h2:mem:payment-concurrency;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
		"spring.jpa.hibernate.ddl-auto=create-drop"
})
class PaymentConcurrencyTest {

	private static final UUID ROOM_TYPE_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");

	@Autowired
	private PaymentService paymentService;

	@Autowired
	private BookingRepository bookingRepository;

	@Autowired
	private PaymentRepository paymentRepository;

	@MockitoSpyBean
	private CardPaymentProcessor processor;

	@Test
	void simultaneousPaymentsForTheSameBookingReachTheProcessorOnce() throws Exception {
		UUID bookingId = seedPendingBooking();
		clearInvocations(processor);

		AtomicInteger successes = new AtomicInteger();
		AtomicInteger failures = new AtomicInteger();
		runConcurrently(4, attempt -> attemptPayment(bookingId, successes, failures));

		assertEquals(1, successes.get(), "exactly one payment request should be accepted");
		assertEquals(3, failures.get(), "the other attempts should be rejected");
		verify(processor, times(1)).process(any(), any());
		assertEquals(1, paymentsFor(bookingId), "only one payment may be persisted");
	}

	private void attemptPayment(UUID bookingId, AtomicInteger successes, AtomicInteger failures) {
		try {
			paymentService.processPayment(new CreatePaymentRequest(bookingId, PaymentMethod.CARD));
			successes.incrementAndGet();
		} catch (RuntimeException exception) {
			failures.incrementAndGet();
		}
	}

	private static void runConcurrently(int attempts, IntConsumer body) throws Exception {
		ExecutorService pool = Executors.newFixedThreadPool(attempts);
		CountDownLatch startTogether = new CountDownLatch(1);
		List<Future<?>> futures = new ArrayList<>();
		for (int i = 0; i < attempts; i++) {
			int index = i;
			futures.add(pool.submit(() -> {
				startTogether.await();
				body.accept(index);
				return null;
			}));
		}
		startTogether.countDown();
		for (Future<?> future : futures) {
			future.get(30, TimeUnit.SECONDS);
		}
		pool.shutdown();
	}

	private UUID seedPendingBooking() {
		Booking booking = new Booking(ROOM_TYPE_ID, LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 3), 1, 1,
				Money.of(new BigDecimal("1000.00")));
		return bookingRepository.save(booking).getId();
	}

	private long paymentsFor(UUID bookingId) {
		return paymentRepository.findAll().stream()
				.filter(payment -> payment.getBookingId().equals(bookingId))
				.count();
	}
}
