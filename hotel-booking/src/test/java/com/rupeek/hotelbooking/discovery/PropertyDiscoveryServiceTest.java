package com.rupeek.hotelbooking.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;

import com.rupeek.hotelbooking.availability.AvailabilityService;
import com.rupeek.hotelbooking.booking.Booking;
import com.rupeek.hotelbooking.booking.BookingRepository;
import com.rupeek.hotelbooking.discovery.dto.PropertyDiscoveryPage;
import com.rupeek.hotelbooking.discovery.dto.PropertyDiscoveryView;
import com.rupeek.hotelbooking.discovery.dto.RoomTypeView;
import com.rupeek.hotelbooking.domain.common.Amenity;
import com.rupeek.hotelbooking.domain.common.Location;
import com.rupeek.hotelbooking.domain.common.Money;
import com.rupeek.hotelbooking.property.Property;
import com.rupeek.hotelbooking.property.PropertyRepository;
import com.rupeek.hotelbooking.property.PropertyStatus;
import com.rupeek.hotelbooking.roomtype.RoomType;
import com.rupeek.hotelbooking.roomtype.RoomTypeRepository;
import com.rupeek.hotelbooking.roomtype.RoomTypeStatus;

@ExtendWith(MockitoExtension.class)
class PropertyDiscoveryServiceTest {

	private static final UUID OWNER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
	private static final UUID PROPERTY_A_ID = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
	private static final UUID PROPERTY_B_ID = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");
	private static final UUID PROPERTY_C_ID = UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc");
	private static final UUID ROOM_TYPE_1_ID = UUID.fromString("11111111-2222-3333-4444-555555555555");
	private static final UUID ROOM_TYPE_2_ID = UUID.fromString("66666666-2222-3333-4444-555555555555");
	private static final UUID ROOM_TYPE_3_ID = UUID.fromString("77777777-2222-3333-4444-555555555555");

	private static final Location LOCATION = new Location("1 MG Road", "Bengaluru", "Karnataka", "India", "560001");
	private static final LocalDate CHECK_IN = LocalDate.of(2026, 1, 10);
	private static final LocalDate CHECK_OUT = LocalDate.of(2026, 1, 13);

	@Mock
	private PropertyRepository propertyRepository;

	@Mock
	private RoomTypeRepository roomTypeRepository;

	@Mock
	private BookingRepository bookingRepository;

	private PropertyDiscoveryService discoveryService;

	@BeforeEach
	void setUp() {
		AvailabilityService availabilityService = new AvailabilityService(roomTypeRepository, propertyRepository,
				bookingRepository);
		discoveryService = new PropertyDiscoveryService(propertyRepository, roomTypeRepository, bookingRepository,
				availabilityService);
	}

	private static Property property(UUID id, String name) {
		Property property = new Property(OWNER_ID, name, name + " description", LOCATION, Set.of(Amenity.WIFI),
				PropertyStatus.ACTIVE);
		ReflectionTestUtils.setField(property, "id", id);
		return property;
	}

	private static RoomType roomType(UUID id, UUID propertyId, String name) {
		return roomType(id, propertyId, name, 5, 2);
	}

	private static RoomType roomType(UUID id, UUID propertyId, String name, int totalRooms, int maxOccupancy) {
		RoomType roomType = new RoomType(propertyId, name, name + " description", totalRooms, maxOccupancy,
				Money.of(new BigDecimal("1000.00")), Set.of(Amenity.GYM), RoomTypeStatus.ACTIVE);
		ReflectionTestUtils.setField(roomType, "id", id);
		return roomType;
	}

	private static Booking booking(UUID roomTypeId, LocalDate checkIn, LocalDate checkOut, int numberOfRooms) {
		return new Booking(roomTypeId, checkIn, checkOut, numberOfRooms, 2, Money.of(new BigDecimal("1000.00")));
	}

	private static Page<Property> pageOf(List<Property> properties, long totalElements) {
		return new PageImpl<>(properties, PageRequest.of(0, 20), totalElements);
	}

	@Test
	void shouldMapPropertyFieldsAndNestedRoomTypes() {
		when(propertyRepository.findForDiscovery(any(), any(Pageable.class)))
				.thenReturn(pageOf(List.of(property(PROPERTY_A_ID, "Alpha")), 1));
		when(roomTypeRepository.findByPropertyIdInAndStatus(any(), eq(RoomTypeStatus.ACTIVE)))
				.thenReturn(List.of(roomType(ROOM_TYPE_1_ID, PROPERTY_A_ID, "Standard")));

		PropertyDiscoveryPage result = discoveryService.discover(null, 0, 20);

		assertEquals(1, result.content().size());
		PropertyDiscoveryView view = result.content().get(0);
		assertEquals(PROPERTY_A_ID, view.id());
		assertEquals("Alpha", view.name());
		assertEquals("Alpha description", view.description());
		assertEquals(LOCATION, view.location());
		assertEquals(Set.of(Amenity.WIFI), view.amenities());

		assertEquals(1, view.roomTypes().size());
		RoomTypeView roomType = view.roomTypes().get(0);
		assertEquals(ROOM_TYPE_1_ID, roomType.id());
		assertEquals("Standard", roomType.name());
		assertEquals(2, roomType.maxOccupancy());
		assertEquals(Money.of(new BigDecimal("1000.00")), roomType.pricePerNight());
		assertEquals(Set.of(Amenity.GYM), roomType.amenities());
	}

	@Test
	void shouldGroupRoomTypesUnderTheirOwnProperty() {
		when(propertyRepository.findForDiscovery(any(), any(Pageable.class)))
				.thenReturn(pageOf(List.of(property(PROPERTY_A_ID, "Alpha"), property(PROPERTY_B_ID, "Bravo")), 2));
		when(roomTypeRepository.findByPropertyIdInAndStatus(any(), eq(RoomTypeStatus.ACTIVE))).thenReturn(List.of(
				roomType(ROOM_TYPE_1_ID, PROPERTY_A_ID, "Standard"),
				roomType(ROOM_TYPE_2_ID, PROPERTY_A_ID, "Deluxe"),
				roomType(ROOM_TYPE_3_ID, PROPERTY_B_ID, "Suite")));

		PropertyDiscoveryPage result = discoveryService.discover(null, 0, 20);

		assertEquals(List.of("Standard", "Deluxe"),
				result.content().get(0).roomTypes().stream().map(RoomTypeView::name).toList());
		assertEquals(List.of("Suite"),
				result.content().get(1).roomTypes().stream().map(RoomTypeView::name).toList());
	}

	@Test
	void shouldFetchRoomTypesInASingleQueryForTheWholePage() {
		when(propertyRepository.findForDiscovery(any(), any(Pageable.class)))
				.thenReturn(pageOf(List.of(property(PROPERTY_A_ID, "Alpha"), property(PROPERTY_B_ID, "Bravo")), 2));
		when(roomTypeRepository.findByPropertyIdInAndStatus(any(), eq(RoomTypeStatus.ACTIVE)))
				.thenReturn(List.of(roomType(ROOM_TYPE_1_ID, PROPERTY_A_ID, "Standard")));

		discoveryService.discover(null, 0, 20);

		verify(roomTypeRepository, times(1)).findByPropertyIdInAndStatus(any(), eq(RoomTypeStatus.ACTIVE));
	}

	@Test
	void shouldFetchPropertyAmenitiesInASingleQueryForTheWholePage() {
		when(propertyRepository.findForDiscovery(any(), any(Pageable.class)))
				.thenReturn(pageOf(List.of(property(PROPERTY_A_ID, "Alpha"), property(PROPERTY_B_ID, "Bravo")), 2));
		when(roomTypeRepository.findByPropertyIdInAndStatus(any(), eq(RoomTypeStatus.ACTIVE))).thenReturn(List.of());

		discoveryService.discover(null, 0, 20);

		verify(propertyRepository, times(1)).findByIdIn(any());
	}

	@Test
	void shouldNotQueryCollectionsWhenPageIsEmpty() {
		when(propertyRepository.findForDiscovery(any(), any(Pageable.class))).thenReturn(pageOf(List.of(), 0));

		PropertyDiscoveryPage result = discoveryService.discover(null, 0, 20);

		assertTrue(result.content().isEmpty());
		verify(propertyRepository, never()).findByIdIn(any());
		verifyNoInteractions(roomTypeRepository);
	}

	@Test
	void shouldUseRequestedPageAndSize() {
		when(propertyRepository.findForDiscovery(any(), any(Pageable.class))).thenReturn(pageOf(List.of(), 0));

		discoveryService.discover(null, 2, 5);

		Pageable pageable = capturedPageable();
		assertEquals(2, pageable.getPageNumber());
		assertEquals(5, pageable.getPageSize());
	}

	@Test
	void shouldApplyDefaultPageAndSizeWhenAbsent() {
		when(propertyRepository.findForDiscovery(any(), any(Pageable.class))).thenReturn(pageOf(List.of(), 0));

		discoveryService.discover(null, null, null);

		Pageable pageable = capturedPageable();
		assertEquals(0, pageable.getPageNumber());
		assertEquals(20, pageable.getPageSize());
	}

	@Test
	void shouldCapPageSizeAtOneHundred() {
		when(propertyRepository.findForDiscovery(any(), any(Pageable.class))).thenReturn(pageOf(List.of(), 0));

		discoveryService.discover(null, 0, 500);

		assertEquals(100, capturedPageable().getPageSize());
	}

	@Test
	void shouldClampNegativePageToZero() {
		when(propertyRepository.findForDiscovery(any(), any(Pageable.class))).thenReturn(pageOf(List.of(), 0));

		discoveryService.discover(null, -3, 10);

		assertEquals(0, capturedPageable().getPageNumber());
	}

	@Test
	void shouldSortByNameThenIdAscending() {
		when(propertyRepository.findForDiscovery(any(), any(Pageable.class))).thenReturn(pageOf(List.of(), 0));

		discoveryService.discover(null, 0, 20);

		Sort sort = capturedPageable().getSort();
		assertEquals(Sort.Direction.ASC, sort.getOrderFor("name").getDirection());
		Sort.Order idOrder = sort.getOrderFor("id");
		assertNotNull(idOrder);
		assertEquals(Sort.Direction.ASC, idOrder.getDirection());
	}

	@Test
	void shouldReturnPaginationMetadata() {
		when(propertyRepository.findForDiscovery(any(), any(Pageable.class)))
				.thenReturn(pageOf(List.of(property(PROPERTY_A_ID, "Alpha")), 45));
		when(roomTypeRepository.findByPropertyIdInAndStatus(any(), eq(RoomTypeStatus.ACTIVE)))
				.thenReturn(List.of());

		PropertyDiscoveryPage result = discoveryService.discover(null, 0, 20);

		assertEquals(0, result.page());
		assertEquals(20, result.size());
		assertEquals(45, result.totalElements());
		assertEquals(3, result.totalPages());
	}

	@Test
	void shouldTrimCityFilter() {
		when(propertyRepository.findForDiscovery(any(), any(Pageable.class))).thenReturn(pageOf(List.of(), 0));

		discoveryService.discover("  Bengaluru  ", 0, 20);

		assertEquals("Bengaluru", capturedCity());
	}

	@Test
	void shouldTreatBlankCityAsNoFilter() {
		when(propertyRepository.findForDiscovery(any(), any(Pageable.class))).thenReturn(pageOf(List.of(), 0));

		discoveryService.discover("   ", 0, 20);

		verify(propertyRepository).findForDiscovery(isNull(), any());
	}

	// --- Date-based discovery -----------------------------------------------

	@Test
	void shouldRequireCheckInAndCheckOutTogether() {
		assertThrows(IllegalArgumentException.class,
				() -> discoveryService.discover(null, 0, 20, CHECK_IN, null));
		assertThrows(IllegalArgumentException.class,
				() -> discoveryService.discover(null, 0, 20, null, CHECK_OUT));
		verifyNoInteractions(propertyRepository, roomTypeRepository, bookingRepository);
	}

	@Test
	void shouldRejectInvalidDateRange() {
		assertThrows(IllegalArgumentException.class,
				() -> discoveryService.discover(null, 0, 20, CHECK_IN, CHECK_IN));
		assertThrows(IllegalArgumentException.class,
				() -> discoveryService.discover(null, 0, 20, CHECK_IN, CHECK_IN.minusDays(1)));
		verifyNoInteractions(propertyRepository, roomTypeRepository, bookingRepository);
	}

	@Test
	void shouldReturnOnlyRoomTypesWithAvailabilityForDates() {
		when(propertyRepository.findForDiscovery(any(), any(Pageable.class)))
				.thenReturn(pageOf(List.of(property(PROPERTY_A_ID, "Alpha")), 1));
		when(roomTypeRepository.findByPropertyIdInAndStatus(any(), eq(RoomTypeStatus.ACTIVE)))
				.thenReturn(List.of(roomType(ROOM_TYPE_1_ID, PROPERTY_A_ID, "Standard"),
						roomType(ROOM_TYPE_2_ID, PROPERTY_A_ID, "Deluxe")));
		// Deluxe holds all five rooms every night; Standard holds none.
		when(bookingRepository.findOverlappingInventoryBookingsForRoomTypes(any(), eq(CHECK_IN), eq(CHECK_OUT)))
				.thenReturn(List.of(booking(ROOM_TYPE_2_ID, CHECK_IN, CHECK_OUT, 5)));

		PropertyDiscoveryPage result = discoveryService.discover(null, 0, 20, CHECK_IN, CHECK_OUT);

		assertEquals(List.of("Standard"),
				result.content().get(0).roomTypes().stream().map(RoomTypeView::name).toList());
		assertEquals(1, result.totalElements());
	}

	@Test
	void shouldExcludePropertiesWithoutAvailableRoomTypesForDates() {
		when(propertyRepository.findForDiscovery(any(), any(Pageable.class)))
				.thenReturn(pageOf(List.of(property(PROPERTY_A_ID, "Alpha")), 1));
		when(roomTypeRepository.findByPropertyIdInAndStatus(any(), eq(RoomTypeStatus.ACTIVE)))
				.thenReturn(List.of(roomType(ROOM_TYPE_1_ID, PROPERTY_A_ID, "Standard")));
		when(bookingRepository.findOverlappingInventoryBookingsForRoomTypes(any(), eq(CHECK_IN), eq(CHECK_OUT)))
				.thenReturn(List.of(booking(ROOM_TYPE_1_ID, CHECK_IN, CHECK_OUT, 5)));

		PropertyDiscoveryPage result = discoveryService.discover(null, 0, 20, CHECK_IN, CHECK_OUT);

		assertTrue(result.content().isEmpty());
		assertEquals(0, result.totalElements());
		assertEquals(0, result.totalPages());
	}

	@Test
	void shouldPageAfterAvailabilityFiltering() {
		when(propertyRepository.findForDiscovery(any(), any(Pageable.class)))
				.thenReturn(pageOf(List.of(property(PROPERTY_A_ID, "Alpha"), property(PROPERTY_B_ID, "Bravo"),
						property(PROPERTY_C_ID, "Charlie")), 3));
		when(roomTypeRepository.findByPropertyIdInAndStatus(any(), eq(RoomTypeStatus.ACTIVE)))
				.thenReturn(List.of(roomType(ROOM_TYPE_1_ID, PROPERTY_A_ID, "A"),
						roomType(ROOM_TYPE_2_ID, PROPERTY_B_ID, "B"),
						roomType(ROOM_TYPE_3_ID, PROPERTY_C_ID, "C")));
		// Bravo is fully booked, so only Alpha and Charlie are discoverable.
		when(bookingRepository.findOverlappingInventoryBookingsForRoomTypes(any(), eq(CHECK_IN), eq(CHECK_OUT)))
				.thenReturn(List.of(booking(ROOM_TYPE_2_ID, CHECK_IN, CHECK_OUT, 5)));

		PropertyDiscoveryPage result = discoveryService.discover(null, 0, 1, CHECK_IN, CHECK_OUT);

		assertEquals(List.of("Alpha"), result.content().stream().map(PropertyDiscoveryView::name).toList());
		assertEquals(2, result.totalElements());
		assertEquals(2, result.totalPages());
	}

	@Test
	void shouldBatchLoadOverlappingBookingsOnceForAllRoomTypes() {
		when(propertyRepository.findForDiscovery(any(), any(Pageable.class)))
				.thenReturn(pageOf(List.of(property(PROPERTY_A_ID, "Alpha"), property(PROPERTY_B_ID, "Bravo")), 2));
		when(roomTypeRepository.findByPropertyIdInAndStatus(any(), eq(RoomTypeStatus.ACTIVE)))
				.thenReturn(List.of(roomType(ROOM_TYPE_1_ID, PROPERTY_A_ID, "A"),
						roomType(ROOM_TYPE_2_ID, PROPERTY_B_ID, "B")));
		when(bookingRepository.findOverlappingInventoryBookingsForRoomTypes(any(), eq(CHECK_IN), eq(CHECK_OUT)))
				.thenReturn(List.of());

		discoveryService.discover(null, 0, 20, CHECK_IN, CHECK_OUT);

		verify(bookingRepository, times(1))
				.findOverlappingInventoryBookingsForRoomTypes(any(), eq(CHECK_IN), eq(CHECK_OUT));
	}

	@Test
	void shouldApplyCityFilterForDateBasedDiscovery() {
		when(propertyRepository.findForDiscovery(any(), any(Pageable.class))).thenReturn(pageOf(List.of(), 0));

		discoveryService.discover("  Bengaluru  ", 0, 20, CHECK_IN, CHECK_OUT);

		assertEquals("Bengaluru", capturedCity());
	}

	@Test
	void shouldNotQueryAvailabilityWhenNoDatesSupplied() {
		when(propertyRepository.findForDiscovery(any(), any(Pageable.class))).thenReturn(pageOf(List.of(), 0));

		discoveryService.discover(null, 0, 20);

		verifyNoInteractions(bookingRepository);
	}

	@Test
	void shouldNotQueryBookingsWhenThereAreNoCandidateProperties() {
		when(propertyRepository.findForDiscovery(any(), any(Pageable.class))).thenReturn(pageOf(List.of(), 0));

		PropertyDiscoveryPage result = discoveryService.discover(null, 0, 20, CHECK_IN, CHECK_OUT);

		assertTrue(result.content().isEmpty());
		verifyNoInteractions(roomTypeRepository, bookingRepository);
	}

	// --- Guest-count filtering ----------------------------------------------

	@Test
	void shouldRequireOneRoomForASingleGuest() {
		when(propertyRepository.findForDiscovery(any(), any(Pageable.class)))
				.thenReturn(pageOf(List.of(property(PROPERTY_A_ID, "Alpha")), 1));
		when(roomTypeRepository.findByPropertyIdInAndStatus(any(), eq(RoomTypeStatus.ACTIVE)))
				.thenReturn(List.of(roomType(ROOM_TYPE_1_ID, PROPERTY_A_ID, "Standard", 1, 2)));

		PropertyDiscoveryPage result = discoveryService.discover(null, 0, 20, null, null, 1);

		assertEquals(1, result.content().size());
	}

	@Test
	void shouldRequireOneRoomWhenGuestsExactlyMatchOneRoomsCapacity() {
		when(propertyRepository.findForDiscovery(any(), any(Pageable.class)))
				.thenReturn(pageOf(List.of(property(PROPERTY_A_ID, "Alpha")), 1));
		when(roomTypeRepository.findByPropertyIdInAndStatus(any(), eq(RoomTypeStatus.ACTIVE)))
				.thenReturn(List.of(roomType(ROOM_TYPE_1_ID, PROPERTY_A_ID, "Standard", 1, 2)));

		// 2 guests in a 2-person room needs a single room, which this room type has.
		PropertyDiscoveryPage result = discoveryService.discover(null, 0, 20, null, null, 2);

		assertEquals(1, result.content().size());
	}

	@Test
	void shouldRequireASecondRoomWhenGuestsExceedOneRoomsCapacity() {
		when(propertyRepository.findForDiscovery(any(), any(Pageable.class)))
				.thenReturn(pageOf(List.of(property(PROPERTY_A_ID, "Alpha")), 1));
		when(roomTypeRepository.findByPropertyIdInAndStatus(any(), eq(RoomTypeStatus.ACTIVE)))
				.thenReturn(List.of(roomType(ROOM_TYPE_1_ID, PROPERTY_A_ID, "Standard", 1, 2)));

		// 3 guests in 2-person rooms needs 2 rooms, but the room type only sells 1.
		PropertyDiscoveryPage result = discoveryService.discover(null, 0, 20, null, null, 3);

		assertTrue(result.content().isEmpty());
		assertEquals(0, result.totalElements());
	}

	@Test
	void shouldComputeTheMinimumRoomsWithCeilingArithmetic() {
		when(propertyRepository.findForDiscovery(any(), any(Pageable.class)))
				.thenReturn(pageOf(List.of(property(PROPERTY_A_ID, "Alpha"), property(PROPERTY_B_ID, "Bravo")), 2));
		when(roomTypeRepository.findByPropertyIdInAndStatus(any(), eq(RoomTypeStatus.ACTIVE))).thenReturn(List.of(
				roomType(ROOM_TYPE_1_ID, PROPERTY_A_ID, "Alpha", 3, 2),
				roomType(ROOM_TYPE_2_ID, PROPERTY_B_ID, "Bravo", 2, 2)));

		// 5 guests in 2-person rooms needs ceil(5/2) = 3 rooms: only Alpha can.
		PropertyDiscoveryPage result = discoveryService.discover(null, 0, 20, null, null, 5);

		assertEquals(List.of("Alpha"), result.content().stream().map(PropertyDiscoveryView::name).toList());
	}

	@Test
	void shouldExcludeRoomTypesWithInsufficientInventoryForTheParty() {
		when(propertyRepository.findForDiscovery(any(), any(Pageable.class)))
				.thenReturn(pageOf(List.of(property(PROPERTY_A_ID, "Alpha")), 1));
		when(roomTypeRepository.findByPropertyIdInAndStatus(any(), eq(RoomTypeStatus.ACTIVE)))
				.thenReturn(List.of(roomType(ROOM_TYPE_1_ID, PROPERTY_A_ID, "Standard", 5, 2)));
		// Four of five rooms are held, so the one free room cannot seat the party.
		when(bookingRepository.findOverlappingInventoryBookingsForRoomTypes(any(), eq(CHECK_IN), eq(CHECK_OUT)))
				.thenReturn(List.of(booking(ROOM_TYPE_1_ID, CHECK_IN, CHECK_OUT, 4)));

		PropertyDiscoveryPage result = discoveryService.discover(null, 0, 20, CHECK_IN, CHECK_OUT, 3);

		assertTrue(result.content().isEmpty());
	}

	@Test
	void shouldIncludeRoomTypesWithEnoughInventoryForTheParty() {
		when(propertyRepository.findForDiscovery(any(), any(Pageable.class)))
				.thenReturn(pageOf(List.of(property(PROPERTY_A_ID, "Alpha")), 1));
		when(roomTypeRepository.findByPropertyIdInAndStatus(any(), eq(RoomTypeStatus.ACTIVE)))
				.thenReturn(List.of(roomType(ROOM_TYPE_1_ID, PROPERTY_A_ID, "Standard", 5, 2)));
		// Three rooms held leaves two free, exactly what the party needs.
		when(bookingRepository.findOverlappingInventoryBookingsForRoomTypes(any(), eq(CHECK_IN), eq(CHECK_OUT)))
				.thenReturn(List.of(booking(ROOM_TYPE_1_ID, CHECK_IN, CHECK_OUT, 3)));

		PropertyDiscoveryPage result = discoveryService.discover(null, 0, 20, CHECK_IN, CHECK_OUT, 3);

		assertEquals(List.of("Alpha"), result.content().stream().map(PropertyDiscoveryView::name).toList());
	}

	@Test
	void shouldFilterUndatedDiscoveryByCapacityWithoutReadingBookings() {
		when(propertyRepository.findForDiscovery(any(), any(Pageable.class)))
				.thenReturn(pageOf(List.of(property(PROPERTY_A_ID, "Alpha")), 1));
		when(roomTypeRepository.findByPropertyIdInAndStatus(any(), eq(RoomTypeStatus.ACTIVE)))
				.thenReturn(List.of(roomType(ROOM_TYPE_1_ID, PROPERTY_A_ID, "Standard", 2, 2)));

		PropertyDiscoveryPage result = discoveryService.discover(null, 0, 20, null, null, 3);

		assertEquals(List.of("Alpha"), result.content().stream().map(PropertyDiscoveryView::name).toList());
		verifyNoInteractions(bookingRepository);
	}

	@Test
	void shouldPageUndatedGuestDiscoveryAfterFiltering() {
		when(propertyRepository.findForDiscovery(any(), any(Pageable.class))).thenReturn(
				pageOf(List.of(property(PROPERTY_A_ID, "Alpha"), property(PROPERTY_B_ID, "Bravo"),
						property(PROPERTY_C_ID, "Charlie")), 3));
		when(roomTypeRepository.findByPropertyIdInAndStatus(any(), eq(RoomTypeStatus.ACTIVE))).thenReturn(List.of(
				roomType(ROOM_TYPE_1_ID, PROPERTY_A_ID, "Alpha", 1, 2),
				roomType(ROOM_TYPE_2_ID, PROPERTY_B_ID, "Bravo", 2, 2),
				roomType(ROOM_TYPE_3_ID, PROPERTY_C_ID, "Charlie", 3, 2)));

		// 3 guests need 2 rooms, so Alpha (1 room) drops out before paging.
		PropertyDiscoveryPage result = discoveryService.discover(null, 0, 1, null, null, 3);

		assertEquals(List.of("Bravo"), result.content().stream().map(PropertyDiscoveryView::name).toList());
		assertEquals(2, result.totalElements());
		assertEquals(2, result.totalPages());
	}

	@Test
	void shouldRejectNonPositiveGuestCounts() {
		assertThrows(IllegalArgumentException.class, () -> discoveryService.discover(null, 0, 20, null, null, 0));
		assertThrows(IllegalArgumentException.class, () -> discoveryService.discover(null, 0, 20, null, null, -1));
		assertThrows(IllegalArgumentException.class,
				() -> discoveryService.discover(null, 0, 20, CHECK_IN, CHECK_OUT, 0));
		verifyNoInteractions(propertyRepository, roomTypeRepository, bookingRepository);
	}

	private Pageable capturedPageable() {
		ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
		verify(propertyRepository).findForDiscovery(any(), captor.capture());
		return captor.getValue();
	}

	private String capturedCity() {
		ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
		verify(propertyRepository).findForDiscovery(captor.capture(), any());
		return captor.getValue();
	}
}
