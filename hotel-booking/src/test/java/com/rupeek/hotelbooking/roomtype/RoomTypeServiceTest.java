package com.rupeek.hotelbooking.roomtype;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.rupeek.hotelbooking.domain.common.Amenity;
import com.rupeek.hotelbooking.domain.common.Money;
import com.rupeek.hotelbooking.property.PropertyRepository;
import com.rupeek.hotelbooking.property.exception.PropertyNotFoundException;
import com.rupeek.hotelbooking.roomtype.dto.CreateRoomTypeRequest;
import com.rupeek.hotelbooking.roomtype.dto.UpdateRoomTypeRequest;
import com.rupeek.hotelbooking.roomtype.exception.RoomTypeAlreadyExistsException;
import com.rupeek.hotelbooking.roomtype.exception.RoomTypeNotFoundException;

@ExtendWith(MockitoExtension.class)
class RoomTypeServiceTest {

	private static final UUID PROPERTY_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

	private static final UUID ROOM_TYPE_ID = UUID.fromString("44444444-4444-4444-4444-444444444444");

	@Mock
	private RoomTypeRepository roomTypeRepository;

	@Mock
	private PropertyRepository propertyRepository;

	private RoomTypeService roomTypeService;

	@BeforeEach
	void setUp() {
		roomTypeService = new RoomTypeService(roomTypeRepository, propertyRepository);
	}

	private static CreateRoomTypeRequest validRequest() {
		return new CreateRoomTypeRequest(PROPERTY_ID, "Deluxe", "A spacious room", 10, 2,
				new BigDecimal("1500.00"), Set.of(Amenity.WIFI));
	}

	private static CreateRoomTypeRequest requestWithName(String name) {
		return new CreateRoomTypeRequest(PROPERTY_ID, name, "A spacious room", 10, 2,
				new BigDecimal("1500.00"), Set.of(Amenity.WIFI));
	}

	private void givenPropertyExistsAndNameIsAvailable() {
		when(propertyRepository.existsById(PROPERTY_ID)).thenReturn(true);
		when(roomTypeRepository.save(any(RoomType.class))).thenAnswer(invocation -> invocation.getArgument(0));
	}

	@Test
	void shouldCreateAndPersistRoomTypeMappingEveryField() {
		givenPropertyExistsAndNameIsAvailable();

		RoomType created = roomTypeService.createRoomType(validRequest());

		assertEquals(PROPERTY_ID, created.getPropertyId());
		assertEquals("Deluxe", created.getName());
		assertEquals("A spacious room", created.getDescription());
		assertEquals(10, created.getTotalRooms());
		assertEquals(2, created.getMaxOccupancy());
		assertEquals(Money.of(new BigDecimal("1500.00")), created.getPricePerNight());
		assertEquals(Set.of(Amenity.WIFI), created.getAmenities());
		verify(roomTypeRepository).save(created);
	}

	@Test
	void shouldDefaultStatusToActive() {
		givenPropertyExistsAndNameIsAvailable();

		RoomType created = roomTypeService.createRoomType(validRequest());

		assertEquals(RoomTypeStatus.ACTIVE, created.getStatus());
	}

	@Test
	void shouldCheckPropertyExistence() {
		givenPropertyExistsAndNameIsAvailable();

		roomTypeService.createRoomType(validRequest());

		verify(propertyRepository).existsById(PROPERTY_ID);
	}

	@Test
	void shouldThrowAndNotSaveWhenPropertyMissing() {
		when(propertyRepository.existsById(PROPERTY_ID)).thenReturn(false);

		PropertyNotFoundException exception = assertThrows(PropertyNotFoundException.class,
				() -> roomTypeService.createRoomType(validRequest()));

		assertTrue(exception.getMessage().contains(PROPERTY_ID.toString()));
		verifyNoInteractions(roomTypeRepository);
	}

	@Test
	void shouldThrowWhenNameAlreadyExistsInSameProperty() {
		when(propertyRepository.existsById(PROPERTY_ID)).thenReturn(true);
		when(roomTypeRepository.existsByPropertyIdAndNameIgnoreCase(PROPERTY_ID, "Deluxe")).thenReturn(true);

		RoomTypeAlreadyExistsException exception = assertThrows(RoomTypeAlreadyExistsException.class,
				() -> roomTypeService.createRoomType(validRequest()));

		assertTrue(exception.getMessage().contains("Deluxe"));
		assertTrue(exception.getMessage().contains(PROPERTY_ID.toString()));
	}

	@Test
	void shouldNotSaveWhenNameAlreadyExists() {
		when(propertyRepository.existsById(PROPERTY_ID)).thenReturn(true);
		when(roomTypeRepository.existsByPropertyIdAndNameIgnoreCase(PROPERTY_ID, "Deluxe")).thenReturn(true);

		assertThrows(RoomTypeAlreadyExistsException.class, () -> roomTypeService.createRoomType(validRequest()));

		verify(roomTypeRepository, never()).save(any(RoomType.class));
	}

	@Test
	void shouldDelegateCaseInsensitiveDuplicateDetectionToRepository() {
		when(propertyRepository.existsById(PROPERTY_ID)).thenReturn(true);
		when(roomTypeRepository.existsByPropertyIdAndNameIgnoreCase(PROPERTY_ID, "deluxe")).thenReturn(true);

		assertThrows(RoomTypeAlreadyExistsException.class,
				() -> roomTypeService.createRoomType(requestWithName("deluxe")));

		// The raw-cased name is passed through so the repository's IgnoreCase match applies.
		verify(roomTypeRepository).existsByPropertyIdAndNameIgnoreCase(PROPERTY_ID, "deluxe");
	}

	@Test
	void shouldStripNameBeforeDuplicateCheck() {
		when(propertyRepository.existsById(PROPERTY_ID)).thenReturn(true);
		when(roomTypeRepository.existsByPropertyIdAndNameIgnoreCase(PROPERTY_ID, "Deluxe")).thenReturn(true);

		assertThrows(RoomTypeAlreadyExistsException.class,
				() -> roomTypeService.createRoomType(requestWithName("  Deluxe  ")));

		verify(roomTypeRepository).existsByPropertyIdAndNameIgnoreCase(PROPERTY_ID, "Deluxe");
	}

	@Test
	void shouldStoreStrippedName() {
		givenPropertyExistsAndNameIsAvailable();

		RoomType created = roomTypeService.createRoomType(requestWithName("  Deluxe  "));

		assertEquals("Deluxe", created.getName());
	}

	@Test
	void shouldAllowSameNameUnderDifferentProperty() {
		UUID otherPropertyId = UUID.fromString("33333333-3333-3333-3333-333333333333");
		when(propertyRepository.existsById(otherPropertyId)).thenReturn(true);
		when(roomTypeRepository.existsByPropertyIdAndNameIgnoreCase(otherPropertyId, "Deluxe")).thenReturn(false);
		when(roomTypeRepository.save(any(RoomType.class))).thenAnswer(invocation -> invocation.getArgument(0));

		RoomType created = roomTypeService.createRoomType(new CreateRoomTypeRequest(otherPropertyId, "Deluxe", null,
				5, 2, new BigDecimal("999.00"), Set.of()));

		assertEquals(otherPropertyId, created.getPropertyId());
		assertEquals("Deluxe", created.getName());
		verify(roomTypeRepository).save(created);
	}

	@Test
	void shouldConvertPriceToMoney() {
		givenPropertyExistsAndNameIsAvailable();

		RoomType created = roomTypeService.createRoomType(new CreateRoomTypeRequest(PROPERTY_ID, "Deluxe", null, 10, 2,
				new BigDecimal("250.50"), Set.of()));

		assertEquals(Money.of(new BigDecimal("250.50")), created.getPricePerNight());
	}

	@Test
	void shouldCreateEvenWhenPropertyStatusIsNotConsulted() {
		// Only existence is checked; the property's status is never loaded, so an
		// inactive property does not prevent creation.
		givenPropertyExistsAndNameIsAvailable();

		RoomType created = roomTypeService.createRoomType(validRequest());

		assertNotNull(created);
		verify(propertyRepository, never()).findById(any());
		verify(roomTypeRepository).save(any(RoomType.class));
	}

	// --- Update -------------------------------------------------------------

	private static RoomType existingRoomType() {
		return new RoomType(PROPERTY_ID, "Deluxe", "A spacious room", 10, 2, Money.of(new BigDecimal("1500.00")),
				Set.of(Amenity.WIFI));
	}

	private static UpdateRoomTypeRequest updateRequest() {
		return new UpdateRoomTypeRequest("Suite", "Updated description", 20, 4, new BigDecimal("3000.00"),
				Set.of(Amenity.GYM));
	}

	@Test
	void shouldUpdateAndPersistRoomType() {
		RoomType existing = existingRoomType();
		when(roomTypeRepository.findById(ROOM_TYPE_ID)).thenReturn(Optional.of(existing));
		when(roomTypeRepository.save(any(RoomType.class))).thenAnswer(invocation -> invocation.getArgument(0));

		RoomType updated = roomTypeService.updateRoomType(ROOM_TYPE_ID, updateRequest());

		assertEquals("Suite", updated.getName());
		assertEquals("Updated description", updated.getDescription());
		assertEquals(20, updated.getTotalRooms());
		assertEquals(4, updated.getMaxOccupancy());
		assertEquals(Money.of(new BigDecimal("3000.00")), updated.getPricePerNight());
		assertEquals(Set.of(Amenity.GYM), updated.getAmenities());
		verify(roomTypeRepository).save(existing);
	}

	@Test
	void shouldThrowAndNotSaveWhenRoomTypeMissing() {
		when(roomTypeRepository.findById(ROOM_TYPE_ID)).thenReturn(Optional.empty());

		RoomTypeNotFoundException exception = assertThrows(RoomTypeNotFoundException.class,
				() -> roomTypeService.updateRoomType(ROOM_TYPE_ID, updateRequest()));

		assertTrue(exception.getMessage().contains(ROOM_TYPE_ID.toString()));
		verify(roomTypeRepository, never()).save(any(RoomType.class));
	}

	@Test
	void shouldThrowWhenDuplicateNameOnUpdate() {
		when(roomTypeRepository.findById(ROOM_TYPE_ID)).thenReturn(Optional.of(existingRoomType()));
		when(roomTypeRepository.existsByPropertyIdAndNameIgnoreCaseAndIdNot(PROPERTY_ID, "Suite", ROOM_TYPE_ID))
				.thenReturn(true);

		RoomTypeAlreadyExistsException exception = assertThrows(RoomTypeAlreadyExistsException.class,
				() -> roomTypeService.updateRoomType(ROOM_TYPE_ID, updateRequest()));

		assertTrue(exception.getMessage().contains("Suite"));
		assertTrue(exception.getMessage().contains(PROPERTY_ID.toString()));
	}

	@Test
	void shouldNotSaveWhenDuplicateNameOnUpdate() {
		when(roomTypeRepository.findById(ROOM_TYPE_ID)).thenReturn(Optional.of(existingRoomType()));
		when(roomTypeRepository.existsByPropertyIdAndNameIgnoreCaseAndIdNot(PROPERTY_ID, "Suite", ROOM_TYPE_ID))
				.thenReturn(true);

		assertThrows(RoomTypeAlreadyExistsException.class,
				() -> roomTypeService.updateRoomType(ROOM_TYPE_ID, updateRequest()));

		verify(roomTypeRepository, never()).save(any(RoomType.class));
	}

	@Test
	void shouldDelegateCaseInsensitiveDuplicateDetectionOnUpdate() {
		when(roomTypeRepository.findById(ROOM_TYPE_ID)).thenReturn(Optional.of(existingRoomType()));
		when(roomTypeRepository.existsByPropertyIdAndNameIgnoreCaseAndIdNot(PROPERTY_ID, "suite", ROOM_TYPE_ID))
				.thenReturn(true);

		UpdateRoomTypeRequest request = new UpdateRoomTypeRequest("suite", null, 20, 4, new BigDecimal("3000.00"),
				Set.of());

		assertThrows(RoomTypeAlreadyExistsException.class,
				() -> roomTypeService.updateRoomType(ROOM_TYPE_ID, request));

		// The raw-cased name is passed through so the repository's IgnoreCase match applies.
		verify(roomTypeRepository).existsByPropertyIdAndNameIgnoreCaseAndIdNot(PROPERTY_ID, "suite", ROOM_TYPE_ID);
	}

	@Test
	void shouldStripNameBeforeDuplicateCheckOnUpdate() {
		when(roomTypeRepository.findById(ROOM_TYPE_ID)).thenReturn(Optional.of(existingRoomType()));
		when(roomTypeRepository.existsByPropertyIdAndNameIgnoreCaseAndIdNot(PROPERTY_ID, "Suite", ROOM_TYPE_ID))
				.thenReturn(true);

		UpdateRoomTypeRequest request = new UpdateRoomTypeRequest("  Suite  ", null, 20, 4, new BigDecimal("3000.00"),
				Set.of());

		assertThrows(RoomTypeAlreadyExistsException.class,
				() -> roomTypeService.updateRoomType(ROOM_TYPE_ID, request));

		verify(roomTypeRepository).existsByPropertyIdAndNameIgnoreCaseAndIdNot(PROPERTY_ID, "Suite", ROOM_TYPE_ID);
	}

	@Test
	void shouldExcludeTheRoomTypeItselfFromTheUniquenessCheck() {
		when(roomTypeRepository.findById(ROOM_TYPE_ID)).thenReturn(Optional.of(existingRoomType()));
		when(roomTypeRepository.existsByPropertyIdAndNameIgnoreCaseAndIdNot(PROPERTY_ID, "Suite", ROOM_TYPE_ID))
				.thenReturn(false);
		when(roomTypeRepository.save(any(RoomType.class))).thenAnswer(invocation -> invocation.getArgument(0));

		roomTypeService.updateRoomType(ROOM_TYPE_ID, updateRequest());

		verify(roomTypeRepository).existsByPropertyIdAndNameIgnoreCaseAndIdNot(PROPERTY_ID, "Suite", ROOM_TYPE_ID);
		verify(roomTypeRepository).save(any(RoomType.class));
	}

	@Test
	void shouldAllowUpdatingWithItsExistingName() {
		when(roomTypeRepository.findById(ROOM_TYPE_ID)).thenReturn(Optional.of(existingRoomType()));
		when(roomTypeRepository.existsByPropertyIdAndNameIgnoreCaseAndIdNot(PROPERTY_ID, "Deluxe", ROOM_TYPE_ID))
				.thenReturn(false);
		when(roomTypeRepository.save(any(RoomType.class))).thenAnswer(invocation -> invocation.getArgument(0));

		UpdateRoomTypeRequest request = new UpdateRoomTypeRequest("Deluxe", "Still Deluxe", 20, 4,
				new BigDecimal("3000.00"), Set.of());

		RoomType updated = roomTypeService.updateRoomType(ROOM_TYPE_ID, request);

		assertEquals("Deluxe", updated.getName());
		assertEquals("Still Deluxe", updated.getDescription());
		verify(roomTypeRepository).save(updated);
	}

	@Test
	void shouldConvertPriceToMoneyOnUpdate() {
		when(roomTypeRepository.findById(ROOM_TYPE_ID)).thenReturn(Optional.of(existingRoomType()));
		when(roomTypeRepository.save(any(RoomType.class))).thenAnswer(invocation -> invocation.getArgument(0));

		UpdateRoomTypeRequest request = new UpdateRoomTypeRequest("Suite", null, 20, 4, new BigDecimal("250.50"),
				Set.of());

		RoomType updated = roomTypeService.updateRoomType(ROOM_TYPE_ID, request);

		assertEquals(Money.of(new BigDecimal("250.50")), updated.getPricePerNight());
	}

	@Test
	void shouldNotCheckPropertyExistenceOnUpdate() {
		when(roomTypeRepository.findById(ROOM_TYPE_ID)).thenReturn(Optional.of(existingRoomType()));
		when(roomTypeRepository.save(any(RoomType.class))).thenAnswer(invocation -> invocation.getArgument(0));

		roomTypeService.updateRoomType(ROOM_TYPE_ID, updateRequest());

		verifyNoInteractions(propertyRepository);
	}

	// --- Activation / deactivation ------------------------------------------

	private static RoomType inactiveRoomType() {
		return new RoomType(PROPERTY_ID, "Deluxe", "A spacious room", 10, 2, Money.of(new BigDecimal("1500.00")),
				Set.of(Amenity.WIFI), RoomTypeStatus.INACTIVE);
	}

	@Test
	void shouldActivateRoomType() {
		RoomType existing = inactiveRoomType();
		when(roomTypeRepository.findById(ROOM_TYPE_ID)).thenReturn(Optional.of(existing));
		when(roomTypeRepository.save(any(RoomType.class))).thenAnswer(invocation -> invocation.getArgument(0));

		RoomType activated = roomTypeService.activateRoomType(ROOM_TYPE_ID);

		assertEquals(RoomTypeStatus.ACTIVE, activated.getStatus());
		verify(roomTypeRepository).save(existing);
	}

	@Test
	void shouldDeactivateRoomType() {
		RoomType existing = existingRoomType(); // ACTIVE by default
		when(roomTypeRepository.findById(ROOM_TYPE_ID)).thenReturn(Optional.of(existing));
		when(roomTypeRepository.save(any(RoomType.class))).thenAnswer(invocation -> invocation.getArgument(0));

		RoomType deactivated = roomTypeService.deactivateRoomType(ROOM_TYPE_ID);

		assertEquals(RoomTypeStatus.INACTIVE, deactivated.getStatus());
		verify(roomTypeRepository).save(existing);
	}

	@Test
	void shouldThrowWhenActivatingMissingRoomType() {
		when(roomTypeRepository.findById(ROOM_TYPE_ID)).thenReturn(Optional.empty());

		RoomTypeNotFoundException exception = assertThrows(RoomTypeNotFoundException.class,
				() -> roomTypeService.activateRoomType(ROOM_TYPE_ID));

		assertTrue(exception.getMessage().contains(ROOM_TYPE_ID.toString()));
		verify(roomTypeRepository, never()).save(any(RoomType.class));
	}

	@Test
	void shouldThrowWhenDeactivatingMissingRoomType() {
		when(roomTypeRepository.findById(ROOM_TYPE_ID)).thenReturn(Optional.empty());

		RoomTypeNotFoundException exception = assertThrows(RoomTypeNotFoundException.class,
				() -> roomTypeService.deactivateRoomType(ROOM_TYPE_ID));

		assertTrue(exception.getMessage().contains(ROOM_TYPE_ID.toString()));
		verify(roomTypeRepository, never()).save(any(RoomType.class));
	}

	@Test
	void repeatedActivationIsIdempotent() {
		RoomType active = existingRoomType(); // already ACTIVE
		when(roomTypeRepository.findById(ROOM_TYPE_ID)).thenReturn(Optional.of(active));
		when(roomTypeRepository.save(any(RoomType.class))).thenAnswer(invocation -> invocation.getArgument(0));

		assertEquals(RoomTypeStatus.ACTIVE, roomTypeService.activateRoomType(ROOM_TYPE_ID).getStatus());
	}

	@Test
	void repeatedDeactivationIsIdempotent() {
		RoomType inactive = inactiveRoomType(); // already INACTIVE
		when(roomTypeRepository.findById(ROOM_TYPE_ID)).thenReturn(Optional.of(inactive));
		when(roomTypeRepository.save(any(RoomType.class))).thenAnswer(invocation -> invocation.getArgument(0));

		assertEquals(RoomTypeStatus.INACTIVE, roomTypeService.deactivateRoomType(ROOM_TYPE_ID).getStatus());
	}

	@Test
	void activationLeavesOtherFieldsUnchanged() {
		RoomType existing = inactiveRoomType();
		when(roomTypeRepository.findById(ROOM_TYPE_ID)).thenReturn(Optional.of(existing));
		when(roomTypeRepository.save(any(RoomType.class))).thenAnswer(invocation -> invocation.getArgument(0));

		RoomType activated = roomTypeService.activateRoomType(ROOM_TYPE_ID);

		assertEquals(PROPERTY_ID, activated.getPropertyId());
		assertEquals("Deluxe", activated.getName());
		assertEquals("A spacious room", activated.getDescription());
		assertEquals(10, activated.getTotalRooms());
		assertEquals(2, activated.getMaxOccupancy());
		assertEquals(Money.of(new BigDecimal("1500.00")), activated.getPricePerNight());
		assertEquals(Set.of(Amenity.WIFI), activated.getAmenities());
	}

	@Test
	void deactivationLeavesOtherFieldsUnchanged() {
		RoomType existing = existingRoomType(); // ACTIVE by default
		when(roomTypeRepository.findById(ROOM_TYPE_ID)).thenReturn(Optional.of(existing));
		when(roomTypeRepository.save(any(RoomType.class))).thenAnswer(invocation -> invocation.getArgument(0));

		RoomType deactivated = roomTypeService.deactivateRoomType(ROOM_TYPE_ID);

		assertEquals(PROPERTY_ID, deactivated.getPropertyId());
		assertEquals("Deluxe", deactivated.getName());
		assertEquals("A spacious room", deactivated.getDescription());
		assertEquals(10, deactivated.getTotalRooms());
		assertEquals(2, deactivated.getMaxOccupancy());
		assertEquals(Money.of(new BigDecimal("1500.00")), deactivated.getPricePerNight());
		assertEquals(Set.of(Amenity.WIFI), deactivated.getAmenities());
	}
}
