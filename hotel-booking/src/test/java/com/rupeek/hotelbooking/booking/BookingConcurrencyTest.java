package com.rupeek.hotelbooking.booking;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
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

import com.rupeek.hotelbooking.booking.dto.CreateBookingRequest;
import com.rupeek.hotelbooking.domain.common.Amenity;
import com.rupeek.hotelbooking.domain.common.Location;
import com.rupeek.hotelbooking.domain.common.Money;
import com.rupeek.hotelbooking.property.Property;
import com.rupeek.hotelbooking.property.PropertyRepository;
import com.rupeek.hotelbooking.property.PropertyStatus;
import com.rupeek.hotelbooking.roomtype.RoomType;
import com.rupeek.hotelbooking.roomtype.RoomTypeRepository;
import com.rupeek.hotelbooking.roomtype.RoomTypeStatus;

/*
 * Runs outside a test transaction (no @Transactional and an in-memory database) so
 * each attempt is a real, separately committed transaction and the pessimistic write
 * lock is genuinely exercised.
 */
@SpringBootTest(properties = {
		"spring.datasource.url=jdbc:h2:mem:booking-concurrency;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
		"spring.jpa.hibernate.ddl-auto=create-drop"
})
class BookingConcurrencyTest {

	private static final UUID OWNER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
	private static final LocalDate CHECK_IN = LocalDate.of(2026, 3, 1);
	private static final LocalDate CHECK_OUT = LocalDate.of(2026, 3, 3);

	@Autowired
	private BookingService bookingService;

	@Autowired
	private BookingRepository bookingRepository;

	@Autowired
	private PropertyRepository propertyRepository;

	@Autowired
	private RoomTypeRepository roomTypeRepository;

	@Test
	void concurrentBookingsForTheLastRoomMustNotOversell() throws Exception {
		UUID roomTypeId = seedRoomTypeWithOneRoom();

		AtomicInteger successes = new AtomicInteger();
		AtomicInteger failures = new AtomicInteger();
		runConcurrently(4, attempt -> attemptBooking(roomTypeId, successes, failures));

		assertEquals(1, successes.get(), "exactly one attempt should win the last room");
		assertEquals(3, failures.get(), "the other attempts should be rejected");
		assertEquals(1, bookingsFor(roomTypeId), "only one booking may be persisted");
	}

	private void attemptBooking(UUID roomTypeId, AtomicInteger successes, AtomicInteger failures) {
		try {
			bookingService.createBooking(new CreateBookingRequest(roomTypeId, CHECK_IN, CHECK_OUT, 1, 1));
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

	private UUID seedRoomTypeWithOneRoom() {
		Property property = new Property(OWNER_ID, "Sunrise Hotel", "A nice place",
				new Location("1 MG Road", "Bengaluru", "Karnataka", "India", "560001"), Set.of(Amenity.WIFI),
				PropertyStatus.ACTIVE);
		UUID propertyId = propertyRepository.save(property).getId();

		RoomType roomType = new RoomType(propertyId, "Single", "The last room", 1, 1,
				Money.of(new BigDecimal("1000.00")), Set.of(Amenity.WIFI), RoomTypeStatus.ACTIVE);
		return roomTypeRepository.save(roomType).getId();
	}

	private long bookingsFor(UUID roomTypeId) {
		return bookingRepository.findAll().stream()
				.filter(booking -> booking.getRoomTypeId().equals(roomTypeId))
				.count();
	}
}
