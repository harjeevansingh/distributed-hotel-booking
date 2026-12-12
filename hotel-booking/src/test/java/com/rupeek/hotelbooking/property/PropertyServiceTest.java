package com.rupeek.hotelbooking.property;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.rupeek.hotelbooking.domain.common.Amenity;
import com.rupeek.hotelbooking.domain.common.Location;
import com.rupeek.hotelbooking.owner.OwnerRepository;
import com.rupeek.hotelbooking.property.dto.CreatePropertyRequest;
import com.rupeek.hotelbooking.property.dto.LocationRequest;
import com.rupeek.hotelbooking.property.dto.UpdatePropertyRequest;
import com.rupeek.hotelbooking.property.exception.OwnerNotFoundException;
import com.rupeek.hotelbooking.property.exception.PropertyNotFoundException;

@ExtendWith(MockitoExtension.class)
class PropertyServiceTest {

	private static final UUID OWNER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");

	private static final UUID PROPERTY_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

	@Mock
	private PropertyRepository propertyRepository;

	@Mock
	private OwnerRepository ownerRepository;

	private PropertyService propertyService;

	@BeforeEach
	void setUp() {
		propertyService = new PropertyService(propertyRepository, ownerRepository);
	}

	private static LocationRequest locationRequest() {
		return new LocationRequest("1 MG Road", "Bengaluru", "Karnataka", "India", "560001");
	}

	private static Location location() {
		return new Location("1 MG Road", "Bengaluru", "Karnataka", "India", "560001");
	}

	private static CreatePropertyRequest validRequest() {
		return new CreatePropertyRequest(OWNER_ID, "Sunrise Hotel", "A nice place", locationRequest(),
				Set.of(Amenity.WIFI));
	}

	@Test
	void shouldCreateAndPersistProperty() {
		when(ownerRepository.existsById(OWNER_ID)).thenReturn(true);
		when(propertyRepository.save(any(Property.class))).thenAnswer(invocation -> invocation.getArgument(0));

		Property created = propertyService.createProperty(validRequest());

		assertEquals(OWNER_ID, created.getOwnerId());
		assertEquals("Sunrise Hotel", created.getName());
		assertEquals("A nice place", created.getDescription());
		assertTrue(created.getAmenities().contains(Amenity.WIFI));
		verify(propertyRepository).save(created);
	}

	@Test
	void shouldMapLocationRequestToDomainLocation() {
		when(ownerRepository.existsById(OWNER_ID)).thenReturn(true);
		when(propertyRepository.save(any(Property.class))).thenAnswer(invocation -> invocation.getArgument(0));

		Property created = propertyService.createProperty(validRequest());

		assertEquals(new Location("1 MG Road", "Bengaluru", "Karnataka", "India", "560001"), created.getLocation());
	}

	@Test
	void shouldCheckExistenceWithRequestOwnerId() {
		when(ownerRepository.existsById(OWNER_ID)).thenReturn(true);
		when(propertyRepository.save(any(Property.class))).thenAnswer(invocation -> invocation.getArgument(0));

		propertyService.createProperty(validRequest());

		verify(ownerRepository).existsById(OWNER_ID);
	}

	@Test
	void shouldThrowAndNotSaveWhenOwnerMissing() {
		when(ownerRepository.existsById(OWNER_ID)).thenReturn(false);

		OwnerNotFoundException exception = assertThrows(OwnerNotFoundException.class,
				() -> propertyService.createProperty(validRequest()));

		assertTrue(exception.getMessage().contains(OWNER_ID.toString()));
		verifyNoInteractions(propertyRepository);
	}

	@Test
	void shouldDefaultStatusToActive() {
		when(ownerRepository.existsById(OWNER_ID)).thenReturn(true);
		when(propertyRepository.save(any(Property.class))).thenAnswer(invocation -> invocation.getArgument(0));

		Property created = propertyService.createProperty(validRequest());

		assertEquals(PropertyStatus.ACTIVE, created.getStatus());
	}

	@Test
	void shouldTreatNullAmenitiesAsEmpty() {
		when(ownerRepository.existsById(OWNER_ID)).thenReturn(true);
		when(propertyRepository.save(any(Property.class))).thenAnswer(invocation -> invocation.getArgument(0));

		CreatePropertyRequest request = new CreatePropertyRequest(OWNER_ID, "Sunrise Hotel", null, locationRequest(),
				null);

		Property created = propertyService.createProperty(request);

		assertTrue(created.getAmenities().isEmpty());
	}

	// --- Update -------------------------------------------------------------

	private static UpdatePropertyRequest updateRequest() {
		return new UpdatePropertyRequest("Updated Hotel", "Updated place", locationRequest(), Set.of(Amenity.GYM));
	}

	@Test
	void shouldUpdateAndPersistExistingProperty() {
		Property existing = new Property(OWNER_ID, "Sunrise Hotel", "A nice place", location(), Set.of(Amenity.WIFI));
		when(propertyRepository.findById(PROPERTY_ID)).thenReturn(Optional.of(existing));
		when(propertyRepository.save(any(Property.class))).thenAnswer(invocation -> invocation.getArgument(0));

		Property updated = propertyService.updateProperty(PROPERTY_ID, updateRequest());

		assertEquals("Updated Hotel", updated.getName());
		assertEquals("Updated place", updated.getDescription());
		assertEquals(location(), updated.getLocation());
		assertEquals(Set.of(Amenity.GYM), updated.getAmenities());
		verify(propertyRepository).save(existing);
	}

	@Test
	void shouldThrowAndNotSaveWhenPropertyMissing() {
		when(propertyRepository.findById(PROPERTY_ID)).thenReturn(Optional.empty());

		PropertyNotFoundException exception = assertThrows(PropertyNotFoundException.class,
				() -> propertyService.updateProperty(PROPERTY_ID, updateRequest()));

		assertTrue(exception.getMessage().contains(PROPERTY_ID.toString()));
		verify(propertyRepository, never()).save(any(Property.class));
	}

	@Test
	void shouldNotChangeOwnerIdOrStatusOnUpdate() {
		Property existing = new Property(OWNER_ID, "Sunrise Hotel", "d", location(), Set.of(),
				PropertyStatus.INACTIVE);
		when(propertyRepository.findById(PROPERTY_ID)).thenReturn(Optional.of(existing));
		when(propertyRepository.save(any(Property.class))).thenAnswer(invocation -> invocation.getArgument(0));

		Property updated = propertyService.updateProperty(PROPERTY_ID, updateRequest());

		assertEquals(OWNER_ID, updated.getOwnerId());
		assertEquals(PropertyStatus.INACTIVE, updated.getStatus());
	}

	@Test
	void shouldExposeUnmodifiableAmenitiesAfterUpdate() {
		Property existing = new Property(OWNER_ID, "Sunrise Hotel", "d", location(), Set.of(Amenity.WIFI));
		when(propertyRepository.findById(PROPERTY_ID)).thenReturn(Optional.of(existing));
		when(propertyRepository.save(any(Property.class))).thenAnswer(invocation -> invocation.getArgument(0));

		Property updated = propertyService.updateProperty(PROPERTY_ID, updateRequest());

		assertThrows(UnsupportedOperationException.class, () -> updated.getAmenities().add(Amenity.SPA));
	}

	// --- Activation / deactivation ------------------------------------------

	@Test
	void shouldActivateExistingProperty() {
		Property existing = new Property(OWNER_ID, "Sunrise Hotel", "d", location(), Set.of(),
				PropertyStatus.INACTIVE);
		when(propertyRepository.findById(PROPERTY_ID)).thenReturn(Optional.of(existing));
		when(propertyRepository.save(any(Property.class))).thenAnswer(invocation -> invocation.getArgument(0));

		Property activated = propertyService.activateProperty(PROPERTY_ID);

		assertEquals(PropertyStatus.ACTIVE, activated.getStatus());
		verify(propertyRepository).save(existing);
	}

	@Test
	void shouldDeactivateExistingProperty() {
		Property existing = new Property(OWNER_ID, "Sunrise Hotel", "d", location(), Set.of(),
				PropertyStatus.ACTIVE);
		when(propertyRepository.findById(PROPERTY_ID)).thenReturn(Optional.of(existing));
		when(propertyRepository.save(any(Property.class))).thenAnswer(invocation -> invocation.getArgument(0));

		Property deactivated = propertyService.deactivateProperty(PROPERTY_ID);

		assertEquals(PropertyStatus.INACTIVE, deactivated.getStatus());
		verify(propertyRepository).save(existing);
	}

	@Test
	void shouldThrowWhenActivatingMissingProperty() {
		when(propertyRepository.findById(PROPERTY_ID)).thenReturn(Optional.empty());

		PropertyNotFoundException exception = assertThrows(PropertyNotFoundException.class,
				() -> propertyService.activateProperty(PROPERTY_ID));

		assertTrue(exception.getMessage().contains(PROPERTY_ID.toString()));
		verify(propertyRepository, never()).save(any(Property.class));
	}

	@Test
	void shouldThrowWhenDeactivatingMissingProperty() {
		when(propertyRepository.findById(PROPERTY_ID)).thenReturn(Optional.empty());

		PropertyNotFoundException exception = assertThrows(PropertyNotFoundException.class,
				() -> propertyService.deactivateProperty(PROPERTY_ID));

		assertTrue(exception.getMessage().contains(PROPERTY_ID.toString()));
		verify(propertyRepository, never()).save(any(Property.class));
	}

	@Test
	void activationLeavesOtherFieldsUnchanged() {
		Property existing = new Property(OWNER_ID, "Sunrise Hotel", "A nice place", location(),
				Set.of(Amenity.WIFI), PropertyStatus.INACTIVE);
		when(propertyRepository.findById(PROPERTY_ID)).thenReturn(Optional.of(existing));
		when(propertyRepository.save(any(Property.class))).thenAnswer(invocation -> invocation.getArgument(0));

		Property activated = propertyService.activateProperty(PROPERTY_ID);

		assertEquals(OWNER_ID, activated.getOwnerId());
		assertEquals("Sunrise Hotel", activated.getName());
		assertEquals("A nice place", activated.getDescription());
		assertEquals(location(), activated.getLocation());
		assertEquals(Set.of(Amenity.WIFI), activated.getAmenities());
	}
}
