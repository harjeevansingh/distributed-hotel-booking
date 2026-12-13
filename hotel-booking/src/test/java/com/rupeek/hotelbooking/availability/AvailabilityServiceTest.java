package com.rupeek.hotelbooking.availability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.rupeek.hotelbooking.booking.Booking;
import com.rupeek.hotelbooking.booking.BookingRepository;
import com.rupeek.hotelbooking.domain.common.Amenity;
import com.rupeek.hotelbooking.domain.common.Location;
import com.rupeek.hotelbooking.domain.common.Money;
import com.rupeek.hotelbooking.property.Property;
import com.rupeek.hotelbooking.property.PropertyRepository;
import com.rupeek.hotelbooking.property.PropertyStatus;
import com.rupeek.hotelbooking.property.exception.PropertyNotFoundException;
import com.rupeek.hotelbooking.roomtype.RoomType;
import com.rupeek.hotelbooking.roomtype.RoomTypeRepository;
import com.rupeek.hotelbooking.roomtype.RoomTypeStatus;
import com.rupeek.hotelbooking.roomtype.exception.RoomTypeNotFoundException;

@ExtendWith(MockitoExtension.class)
class AvailabilityServiceTest {

	private static final UUID OWNER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
	private static final UUID PROPERTY_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
	private static final UUID ROOM_TYPE_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");

	private static final LocalDate CHECK_IN = LocalDate.of(2026, 1, 10);
	private static final LocalDate CHECK_OUT = LocalDate.of(2026, 1, 13);

	private static final Location LOCATION = new Location("1 MG Road", "Bengaluru", "Karnataka", "India", "560001");

	@Mock
	private RoomTypeRepository roomTypeRepository;

	@Mock
	private PropertyRepository propertyRepository;

	@Mock
	private BookingRepository bookingRepository;

	private AvailabilityService availabilityService;

	@BeforeEach
	void setUp() {
		availabilityService = new AvailabilityService(roomTypeRepository, propertyRepository, bookingRepository);
	}

	private static RoomType roomType(int totalRooms, RoomTypeStatus status) {
		return new RoomType(PROPERTY_ID, "Deluxe", "A spacious room", totalRooms, 2,
				Money.of(new BigDecimal("1000.00")), Set.of(Amenity.WIFI), status);
	}

	private static Property property(PropertyStatus status) {
		return new Property(OWNER_ID, "Sunrise Hotel", "A nice place", LOCATION, Set.of(Amenity.WIFI), status);
	}

	private static Booking booking(LocalDate checkIn, LocalDate checkOut, int numberOfRooms) {
		return new Booking(ROOM_TYPE_ID, checkIn, checkOut, numberOfRooms, 2, Money.of(new BigDecimal("1000.00")));
	}

	private void givenActiveRoomTypeAndProperty(int totalRooms) {
		when(roomTypeRepository.findById(ROOM_TYPE_ID)).thenReturn(Optional.of(roomType(totalRooms, RoomTypeStatus.ACTIVE)));
		when(propertyRepository.findById(PROPERTY_ID)).thenReturn(Optional.of(property(PropertyStatus.ACTIVE)));
	}

	private void givenOverlappingBookings(Booking... bookings) {
		when(bookingRepository.findOverlappingInventoryBookings(ROOM_TYPE_ID, CHECK_IN, CHECK_OUT))
				.thenReturn(List.of(bookings));
	}

	private int availableRooms() {
		return availabilityService.getAvailableRooms(ROOM_TYPE_ID, CHECK_IN, CHECK_OUT);
	}

	@Test
	void shouldReturnFullCapacityWhenNoBookings() {
		givenActiveRoomTypeAndProperty(5);
		givenOverlappingBookings();

		assertEquals(5, availableRooms());
	}

	@Test
	void shouldSubtractASingleOverlappingBooking() {
		givenActiveRoomTypeAndProperty(5);
		givenOverlappingBookings(booking(CHECK_IN, LocalDate.of(2026, 1, 12), 2));

		assertEquals(3, availableRooms());
	}

	@Test
	void shouldAddBookingsThatShareTheSameNight() {
		givenActiveRoomTypeAndProperty(8);
		givenOverlappingBookings(
				booking(CHECK_IN, LocalDate.of(2026, 1, 12), 2),
				booking(LocalDate.of(2026, 1, 11), CHECK_OUT, 3));

		// Night 11 has 2 + 3 = 5 rooms held; that is the peak.
		assertEquals(3, availableRooms());
	}

	@Test
	void shouldUseTheBusiestNightRatherThanTheTotalAcrossTheStay() {
		givenActiveRoomTypeAndProperty(5);
		givenOverlappingBookings(
				booking(CHECK_IN, LocalDate.of(2026, 1, 11), 4),
				booking(LocalDate.of(2026, 1, 12), CHECK_OUT, 1));

		// Nights hold 4, 0 and 1 rooms; the peak is 4, so one room remains.
		assertEquals(1, availableRooms());
	}

	@Test
	void shouldTreatCheckOutAsExclusiveOnBothSides() {
		givenActiveRoomTypeAndProperty(5);
		givenOverlappingBookings(
				booking(LocalDate.of(2026, 1, 8), CHECK_IN, 3),
				booking(CHECK_OUT, LocalDate.of(2026, 1, 15), 3));

		assertEquals(5, availableRooms());
	}

	@Test
	void shouldReturnZeroWhenCommitmentsExceedCapacity() {
		givenActiveRoomTypeAndProperty(2);
		givenOverlappingBookings(booking(CHECK_IN, CHECK_OUT, 5));

		assertEquals(0, availableRooms());
	}

	@Test
	void shouldReturnZeroForAnInactiveRoomType() {
		when(roomTypeRepository.findById(ROOM_TYPE_ID)).thenReturn(Optional.of(roomType(5, RoomTypeStatus.INACTIVE)));

		assertEquals(0, availableRooms());
		verifyNoInteractions(propertyRepository, bookingRepository);
	}

	@Test
	void shouldReturnZeroForAnInactiveProperty() {
		when(roomTypeRepository.findById(ROOM_TYPE_ID)).thenReturn(Optional.of(roomType(5, RoomTypeStatus.ACTIVE)));
		when(propertyRepository.findById(PROPERTY_ID)).thenReturn(Optional.of(property(PropertyStatus.INACTIVE)));

		assertEquals(0, availableRooms());
		verifyNoInteractions(bookingRepository);
	}

	@Test
	void shouldThrowWhenRoomTypeIsMissing() {
		when(roomTypeRepository.findById(ROOM_TYPE_ID)).thenReturn(Optional.empty());

		assertThrows(RoomTypeNotFoundException.class, this::availableRooms);
	}

	@Test
	void shouldThrowWhenPropertyIsMissing() {
		when(roomTypeRepository.findById(ROOM_TYPE_ID)).thenReturn(Optional.of(roomType(5, RoomTypeStatus.ACTIVE)));
		when(propertyRepository.findById(PROPERTY_ID)).thenReturn(Optional.empty());

		assertThrows(PropertyNotFoundException.class, this::availableRooms);
	}

	@Test
	void shouldRejectNullInputs() {
		assertThrows(IllegalArgumentException.class,
				() -> availabilityService.getAvailableRooms(null, CHECK_IN, CHECK_OUT));
		assertThrows(IllegalArgumentException.class,
				() -> availabilityService.getAvailableRooms(ROOM_TYPE_ID, null, CHECK_OUT));
		assertThrows(IllegalArgumentException.class,
				() -> availabilityService.getAvailableRooms(ROOM_TYPE_ID, CHECK_IN, null));
		verifyNoInteractions(roomTypeRepository, propertyRepository, bookingRepository);
	}

	@Test
	void shouldRejectCheckInNotBeforeCheckOut() {
		assertThrows(IllegalArgumentException.class,
				() -> availabilityService.getAvailableRooms(ROOM_TYPE_ID, CHECK_IN, CHECK_IN));
		assertThrows(IllegalArgumentException.class,
				() -> availabilityService.getAvailableRooms(ROOM_TYPE_ID, CHECK_IN, CHECK_IN.minusDays(1)));
		verifyNoInteractions(roomTypeRepository, propertyRepository, bookingRepository);
	}
}
