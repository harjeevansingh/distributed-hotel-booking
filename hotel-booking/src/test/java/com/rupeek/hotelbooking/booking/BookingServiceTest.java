package com.rupeek.hotelbooking.booking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.rupeek.hotelbooking.availability.AvailabilityService;
import com.rupeek.hotelbooking.booking.dto.CreateBookingRequest;
import com.rupeek.hotelbooking.domain.common.Amenity;
import com.rupeek.hotelbooking.domain.common.BookingStatus;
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
class BookingServiceTest {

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

	@Mock
	private AvailabilityService availabilityService;

	private BookingService bookingService;

	@BeforeEach
	void setUp() {
		bookingService = new BookingService(roomTypeRepository, propertyRepository, bookingRepository,
				availabilityService);
	}

	private static RoomType roomType(RoomTypeStatus status) {
		RoomType roomType = new RoomType(PROPERTY_ID, "Deluxe", "A spacious room", 5, 2, Money.of(new BigDecimal("1000.00")),
				Set.of(Amenity.WIFI), status);
		ReflectionTestUtils.setField(roomType, "id", ROOM_TYPE_ID);
		return roomType;
	}

	private static Property property(PropertyStatus status) {
		return new Property(OWNER_ID, "Sunrise Hotel", "A nice place", LOCATION, Set.of(Amenity.WIFI), status);
	}

	private static CreateBookingRequest request(int numberOfRooms) {
		return new CreateBookingRequest(ROOM_TYPE_ID, CHECK_IN, CHECK_OUT, numberOfRooms, 2);
	}

	private RoomType givenActiveRoomTypeAndProperty(int availableRooms) {
		RoomType roomType = roomType(RoomTypeStatus.ACTIVE);
		when(roomTypeRepository.findByIdForUpdate(ROOM_TYPE_ID)).thenReturn(Optional.of(roomType));
		when(propertyRepository.findById(PROPERTY_ID)).thenReturn(Optional.of(property(PropertyStatus.ACTIVE)));
		when(availabilityService.availableRoomsFor(any(), any(), any(), any(), any())).thenReturn(availableRooms);
		return roomType;
	}

	@Test
	void shouldCreateBookingWithRoomTypePriceAndCalculatedTotal() {
		givenActiveRoomTypeAndProperty(3);
		when(bookingRepository.save(any(Booking.class))).thenAnswer(invocation -> invocation.getArgument(0));

		Booking booking = bookingService.createBooking(request(2));

		assertEquals(ROOM_TYPE_ID, booking.getRoomTypeId());
		assertEquals(CHECK_IN, booking.getCheckInDate());
		assertEquals(CHECK_OUT, booking.getCheckOutDate());
		assertEquals(2, booking.getNumberOfRooms());
		assertEquals(2, booking.getNumberOfGuests());
		assertEquals(Money.of(new BigDecimal("1000.00")), booking.getPricePerNight());
		// 1000.00 x 2 rooms x 3 nights
		assertEquals(Money.of(new BigDecimal("6000.00")), booking.getTotalAmount());
		assertEquals(BookingStatus.PENDING_PAYMENT, booking.getStatus());
		verify(bookingRepository).save(booking);
	}

	@Test
	void shouldLoadRoomTypeThroughTheWriteLockFinder() {
		givenActiveRoomTypeAndProperty(3);
		when(bookingRepository.save(any(Booking.class))).thenAnswer(invocation -> invocation.getArgument(0));

		bookingService.createBooking(request(1));

		verify(roomTypeRepository).findByIdForUpdate(ROOM_TYPE_ID);
		verify(roomTypeRepository, never()).findById(any());
	}

	@Test
	void shouldDelegateTheAvailabilityCheckToAvailabilityService() {
		RoomType roomType = givenActiveRoomTypeAndProperty(1);
		when(bookingRepository.save(any(Booking.class))).thenAnswer(invocation -> invocation.getArgument(0));

		bookingService.createBooking(request(1));

		verify(availabilityService).availableRoomsFor(eq(roomType), eq(PropertyStatus.ACTIVE), any(), eq(CHECK_IN),
				eq(CHECK_OUT));
	}

	@Test
	void shouldRejectWhenRequestedRoomsExceedAvailability() {
		givenActiveRoomTypeAndProperty(1);

		IllegalStateException exception = assertThrows(IllegalStateException.class,
				() -> bookingService.createBooking(request(2)));

		assertTrue(exception.getMessage().contains("available"));
		verify(bookingRepository, never()).save(any(Booking.class));
	}

	@Test
	void shouldRejectWhenRoomTypeIsMissing() {
		when(roomTypeRepository.findByIdForUpdate(ROOM_TYPE_ID)).thenReturn(Optional.empty());

		assertThrows(RoomTypeNotFoundException.class, () -> bookingService.createBooking(request(1)));

		verifyNoInteractions(propertyRepository, bookingRepository, availabilityService);
	}

	@Test
	void shouldRejectWhenRoomTypeIsInactive() {
		when(roomTypeRepository.findByIdForUpdate(ROOM_TYPE_ID))
				.thenReturn(Optional.of(roomType(RoomTypeStatus.INACTIVE)));

		assertThrows(IllegalStateException.class, () -> bookingService.createBooking(request(1)));

		verifyNoInteractions(propertyRepository, bookingRepository, availabilityService);
	}

	@Test
	void shouldRejectWhenPropertyIsMissing() {
		when(roomTypeRepository.findByIdForUpdate(ROOM_TYPE_ID))
				.thenReturn(Optional.of(roomType(RoomTypeStatus.ACTIVE)));
		when(propertyRepository.findById(PROPERTY_ID)).thenReturn(Optional.empty());

		assertThrows(PropertyNotFoundException.class, () -> bookingService.createBooking(request(1)));

		verifyNoInteractions(bookingRepository, availabilityService);
	}

	@Test
	void shouldRejectWhenPropertyIsInactive() {
		when(roomTypeRepository.findByIdForUpdate(ROOM_TYPE_ID))
				.thenReturn(Optional.of(roomType(RoomTypeStatus.ACTIVE)));
		when(propertyRepository.findById(PROPERTY_ID)).thenReturn(Optional.of(property(PropertyStatus.INACTIVE)));

		assertThrows(IllegalStateException.class, () -> bookingService.createBooking(request(1)));

		verifyNoInteractions(bookingRepository, availabilityService);
	}

	// --- Guest capacity -----------------------------------------------------

	@Test
	void shouldAcceptGuestsWithinTheCombinedRoomCapacity() {
		givenActiveRoomTypeAndProperty(2);
		when(bookingRepository.save(any(Booking.class))).thenAnswer(invocation -> invocation.getArgument(0));

		// 2 rooms x maxOccupancy 2 = 4 seats; 3 guests fit.
		Booking booking = bookingService.createBooking(new CreateBookingRequest(ROOM_TYPE_ID, CHECK_IN, CHECK_OUT, 2, 3));

		assertEquals(3, booking.getNumberOfGuests());
		verify(bookingRepository).save(booking);
	}

	@Test
	void shouldAcceptGuestsExactlyAtTheCombinedRoomCapacity() {
		givenActiveRoomTypeAndProperty(2);
		when(bookingRepository.save(any(Booking.class))).thenAnswer(invocation -> invocation.getArgument(0));

		// 2 rooms x maxOccupancy 2 = 4 seats; exactly 4 guests fit.
		Booking booking = bookingService.createBooking(new CreateBookingRequest(ROOM_TYPE_ID, CHECK_IN, CHECK_OUT, 2, 4));

		assertEquals(4, booking.getNumberOfGuests());
		verify(bookingRepository).save(booking);
	}

	@Test
	void shouldRejectGuestsExceedingTheCombinedRoomCapacityBeforeInventoryWork() {
		when(roomTypeRepository.findByIdForUpdate(ROOM_TYPE_ID))
				.thenReturn(Optional.of(roomType(RoomTypeStatus.ACTIVE)));
		when(propertyRepository.findById(PROPERTY_ID)).thenReturn(Optional.of(property(PropertyStatus.ACTIVE)));

		// 2 rooms x maxOccupancy 2 = 4 seats; 5 guests do not fit.
		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> bookingService.createBooking(new CreateBookingRequest(ROOM_TYPE_ID, CHECK_IN, CHECK_OUT, 2, 5)));

		assertTrue(exception.getMessage().contains("capacity"));
		verifyNoInteractions(bookingRepository, availabilityService);
	}

	// --- Date validation ----------------------------------------------------

	@Test
	void shouldRejectReversedDatesBeforeAnyInventoryWork() {
		when(roomTypeRepository.findByIdForUpdate(ROOM_TYPE_ID))
				.thenReturn(Optional.of(roomType(RoomTypeStatus.ACTIVE)));
		when(propertyRepository.findById(PROPERTY_ID)).thenReturn(Optional.of(property(PropertyStatus.ACTIVE)));

		assertThrows(IllegalArgumentException.class,
				() -> bookingService.createBooking(new CreateBookingRequest(ROOM_TYPE_ID, CHECK_OUT, CHECK_IN, 1, 1)));

		verifyNoInteractions(bookingRepository, availabilityService);
	}

	@Test
	void shouldRejectEqualDatesBeforeAnyInventoryWork() {
		when(roomTypeRepository.findByIdForUpdate(ROOM_TYPE_ID))
				.thenReturn(Optional.of(roomType(RoomTypeStatus.ACTIVE)));
		when(propertyRepository.findById(PROPERTY_ID)).thenReturn(Optional.of(property(PropertyStatus.ACTIVE)));

		assertThrows(IllegalArgumentException.class,
				() -> bookingService.createBooking(new CreateBookingRequest(ROOM_TYPE_ID, CHECK_IN, CHECK_IN, 1, 1)));

		verifyNoInteractions(bookingRepository, availabilityService);
	}

	@Test
	void shouldRejectNullDatesBeforeAnyInventoryWork() {
		when(roomTypeRepository.findByIdForUpdate(ROOM_TYPE_ID))
				.thenReturn(Optional.of(roomType(RoomTypeStatus.ACTIVE)));
		when(propertyRepository.findById(PROPERTY_ID)).thenReturn(Optional.of(property(PropertyStatus.ACTIVE)));

		assertThrows(IllegalArgumentException.class,
				() -> bookingService.createBooking(new CreateBookingRequest(ROOM_TYPE_ID, null, CHECK_OUT, 1, 1)));

		verifyNoInteractions(bookingRepository, availabilityService);
	}
}
