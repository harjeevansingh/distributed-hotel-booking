package com.rupeek.hotelbooking.cancellation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import com.rupeek.hotelbooking.availability.AvailabilityService;
import com.rupeek.hotelbooking.booking.Booking;
import com.rupeek.hotelbooking.booking.BookingRepository;
import com.rupeek.hotelbooking.cancellation.refund.MockRefundProcessor;
import com.rupeek.hotelbooking.domain.common.Amenity;
import com.rupeek.hotelbooking.domain.common.BookingStatus;
import com.rupeek.hotelbooking.domain.common.Location;
import com.rupeek.hotelbooking.domain.common.Money;
import com.rupeek.hotelbooking.domain.common.PaymentMethod;
import com.rupeek.hotelbooking.payment.Payment;
import com.rupeek.hotelbooking.payment.PaymentRepository;
import com.rupeek.hotelbooking.payment.PaymentService;
import com.rupeek.hotelbooking.payment.dto.CreatePaymentRequest;
import com.rupeek.hotelbooking.property.Property;
import com.rupeek.hotelbooking.property.PropertyRepository;
import com.rupeek.hotelbooking.property.PropertyStatus;
import com.rupeek.hotelbooking.roomtype.RoomType;
import com.rupeek.hotelbooking.roomtype.RoomTypeRepository;
import com.rupeek.hotelbooking.roomtype.RoomTypeStatus;

/*
 * Runs outside a test transaction (no @Transactional and an in-memory database) so
 * each request is a real, separately committed transaction and the row locks are
 * genuinely exercised. A fixed clock keeps the refund policy deterministic.
 */
@SpringBootTest(properties = {
		"spring.datasource.url=jdbc:h2:mem:cancellation;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
		"spring.jpa.hibernate.ddl-auto=create-drop"
})
class CancellationIntegrationTest {

	private static final UUID OWNER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
	private static final LocalDate CHECK_IN = LocalDate.of(2026, 6, 1);
	private static final LocalDate CHECK_OUT = LocalDate.of(2026, 6, 3);

	@TestConfiguration
	static class FixedClockConfig {

		/** 2026-05-01 is more than 24 hours before the seeded check-in of 2026-06-01. */
		@Bean
		@Primary
		Clock fixedClock() {
			return Clock.fixed(Instant.parse("2026-05-01T10:00:00Z"), ZoneOffset.UTC);
		}
	}

	@Autowired
	private CancellationService cancellationService;

	@Autowired
	private PaymentService paymentService;

	@Autowired
	private AvailabilityService availabilityService;

	@Autowired
	private BookingRepository bookingRepository;

	@Autowired
	private PaymentRepository paymentRepository;

	@Autowired
	private PropertyRepository propertyRepository;

	@Autowired
	private RoomTypeRepository roomTypeRepository;

	@MockitoSpyBean
	private MockRefundProcessor refundProcessor;

	@Test
	void cancellingABookingReleasesItsInventory() {
		UUID roomTypeId = seedRoomTypeWithOneRoom();
		UUID bookingId = seedPendingBooking(roomTypeId);

		assertEquals(0, availabilityService.getAvailableRooms(roomTypeId, CHECK_IN, CHECK_OUT));

		cancellationService.cancelBooking(bookingId);

		assertEquals(1, availabilityService.getAvailableRooms(roomTypeId, CHECK_IN, CHECK_OUT));
	}

	@Test
	void simultaneousCancellationsRefundOnlyOnce() throws Exception {
		UUID roomTypeId = seedRoomTypeWithOneRoom();
		UUID bookingId = seedConfirmedBooking(roomTypeId);
		clearInvocations(refundProcessor);

		AtomicInteger successes = new AtomicInteger();
		AtomicInteger failures = new AtomicInteger();
		runConcurrently(4, () -> {
			try {
				cancellationService.cancelBooking(bookingId);
				successes.incrementAndGet();
			} catch (RuntimeException exception) {
				failures.incrementAndGet();
			}
		});

		assertEquals(1, successes.get(), "exactly one cancellation should be accepted");
		assertEquals(3, failures.get(), "the other attempts should be rejected");
		verify(refundProcessor, times(1)).refund(any(), any());
		assertEquals(BookingStatus.CANCELLED, bookingRepository.findById(bookingId).orElseThrow().getStatus());
	}

	@Test
	void simultaneousPaymentAndCancellationLeaveAValidState() throws Exception {
		UUID roomTypeId = seedRoomTypeWithOneRoom();
		UUID bookingId = seedPendingBooking(roomTypeId);

		runTogether(
				() -> attempt(() -> paymentService
						.processPayment(new CreatePaymentRequest(bookingId, PaymentMethod.CARD))),
				() -> attempt(() -> cancellationService.cancelBooking(bookingId)));

		// Whichever wins the row lock, the booking settles as cancelled — never a
		// half-applied state such as confirmed-but-refund-unknown.
		assertEquals(BookingStatus.CANCELLED, bookingRepository.findById(bookingId).orElseThrow().getStatus());
		assertTrue(paymentsFor(bookingId) <= 1, "at most one payment may be persisted");
	}

	private static void attempt(Runnable action) {
		try {
			action.run();
		} catch (RuntimeException exception) {
			// The losing attempt is expected to be rejected by the settled state.
		}
	}

	private long paymentsFor(UUID bookingId) {
		return paymentRepository.findAll().stream()
				.filter(payment -> payment.getBookingId().equals(bookingId))
				.count();
	}

	private static void runConcurrently(int attempts, Runnable task) throws Exception {
		Runnable[] tasks = new Runnable[attempts];
		Arrays.fill(tasks, task);
		runTogether(tasks);
	}

	private static void runTogether(Runnable... tasks) throws Exception {
		ExecutorService pool = Executors.newFixedThreadPool(tasks.length);
		CountDownLatch startTogether = new CountDownLatch(1);
		List<Future<?>> futures = new ArrayList<>();
		for (Runnable task : tasks) {
			futures.add(pool.submit(() -> {
				startTogether.await();
				task.run();
				return null;
			}));
		}
		startTogether.countDown();
		for (Future<?> future : futures) {
			future.get(30, TimeUnit.SECONDS);
		}
		pool.shutdown();
	}

	private UUID seedRoomTypeWithOneRoom() {
		Property property = new Property(OWNER_ID, "Sunrise Hotel", "A nice place",
				new Location("1 MG Road", "Bengaluru", "Karnataka", "India", "560001"), Set.of(Amenity.WIFI),
				PropertyStatus.ACTIVE);
		UUID propertyId = propertyRepository.save(property).getId();

		RoomType roomType = new RoomType(propertyId, "Single", "The last room", 1, 1,
				Money.of(new BigDecimal("1000.00")), Set.of(Amenity.WIFI), RoomTypeStatus.ACTIVE);
		return roomTypeRepository.save(roomType).getId();
	}

	private UUID seedPendingBooking(UUID roomTypeId) {
		Booking booking = new Booking(roomTypeId, CHECK_IN, CHECK_OUT, 1, 1, Money.of(new BigDecimal("1000.00")));
		return bookingRepository.save(booking).getId();
	}

	private UUID seedConfirmedBooking(UUID roomTypeId) {
		Booking booking = bookingRepository.findById(seedPendingBooking(roomTypeId)).orElseThrow();

		Payment payment = new Payment(booking.getId(), booking.getTotalAmount(), PaymentMethod.CARD);
		payment.markSucceeded("CARD-seed");
		paymentRepository.save(payment);

		booking.confirm();
		return bookingRepository.save(booking).getId();
	}
}
