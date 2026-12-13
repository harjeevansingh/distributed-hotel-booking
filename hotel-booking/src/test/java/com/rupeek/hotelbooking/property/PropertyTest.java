package com.rupeek.hotelbooking.property;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.rupeek.hotelbooking.domain.common.Amenity;
import com.rupeek.hotelbooking.domain.common.Location;

class PropertyTest {

	private static final UUID OWNER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");

	private static Location location() {
		return new Location("1 MG Road", "Bengaluru", "Karnataka", "India", "560001");
	}

	private static Property validProperty() {
		return new Property(OWNER_ID, "Sunrise Hotel", "A nice place", location(),
				Set.of(Amenity.WIFI, Amenity.PARKING));
	}

	// --- Valid construction -------------------------------------------------

	@Test
	void shouldCreateValidProperty() {
		Property property = validProperty();
		assertEquals(OWNER_ID, property.getOwnerId());
		assertEquals("Sunrise Hotel", property.getName());
		assertEquals("A nice place", property.getDescription());
		assertEquals(location(), property.getLocation());
		assertTrue(property.getAmenities().contains(Amenity.WIFI));
		assertTrue(property.getAmenities().contains(Amenity.PARKING));
	}

	// --- Validation ---------------------------------------------------------

	@Test
	void shouldRejectNullOwnerId() {
		assertThrows(IllegalArgumentException.class,
				() -> new Property(null, "Sunrise Hotel", "d", location(), Set.of()));
	}

	@Test
	void shouldRejectNullOrBlankName() {
		assertThrows(IllegalArgumentException.class,
				() -> new Property(OWNER_ID, null, "d", location(), Set.of()));
		assertThrows(IllegalArgumentException.class,
				() -> new Property(OWNER_ID, "   ", "d", location(), Set.of()));
	}

	@Test
	void shouldRejectNullLocation() {
		assertThrows(IllegalArgumentException.class,
				() -> new Property(OWNER_ID, "Sunrise Hotel", "d", null, Set.of()));
	}

	@Test
	void shouldAcceptNameAtMaxLength() {
		String name = "x".repeat(150);
		assertEquals(name, new Property(OWNER_ID, name, "d", location(), Set.of()).getName());
	}

	@Test
	void shouldRejectNameOverMaxLength() {
		assertThrows(IllegalArgumentException.class,
				() -> new Property(OWNER_ID, "x".repeat(151), "d", location(), Set.of()));
	}

	@Test
	void shouldAllowNullDescription() {
		assertEquals(null, new Property(OWNER_ID, "Sunrise Hotel", null, location(), Set.of()).getDescription());
	}

	@Test
	void shouldAcceptDescriptionAtMaxLength() {
		String description = "x".repeat(2000);
		assertEquals(description,
				new Property(OWNER_ID, "Sunrise Hotel", description, location(), Set.of()).getDescription());
	}

	@Test
	void shouldRejectDescriptionOverMaxLength() {
		assertThrows(IllegalArgumentException.class,
				() -> new Property(OWNER_ID, "Sunrise Hotel", "x".repeat(2001), location(), Set.of()));
	}

	// --- Status -------------------------------------------------------------

	@Test
	void shouldDefaultStatusToActive() {
		assertEquals(PropertyStatus.ACTIVE, validProperty().getStatus());
	}

	@Test
	void shouldAllowExplicitStatus() {
		Property property = new Property(OWNER_ID, "Sunrise Hotel", "d", location(), Set.of(),
				PropertyStatus.INACTIVE);
		assertEquals(PropertyStatus.INACTIVE, property.getStatus());
	}

	// --- Normalization ------------------------------------------------------

	@Test
	void shouldStripName() {
		assertEquals("Sunrise Hotel",
				new Property(OWNER_ID, "  Sunrise Hotel  ", "d", location(), Set.of()).getName());
	}

	// --- Amenities ----------------------------------------------------------

	@Test
	void shouldAllowEmptyAmenities() {
		Property property = new Property(OWNER_ID, "Sunrise Hotel", "d", location(), Set.of());
		assertTrue(property.getAmenities().isEmpty());
	}

	@Test
	void shouldTreatNullAmenitiesAsEmpty() {
		Property property = new Property(OWNER_ID, "Sunrise Hotel", "d", location(), null);
		assertTrue(property.getAmenities().isEmpty());
	}

	@Test
	void shouldDefensivelyCopyAmenities() {
		Set<Amenity> source = new HashSet<>();
		source.add(Amenity.WIFI);

		Property property = new Property(OWNER_ID, "Sunrise Hotel", "d", location(), source);

		source.add(Amenity.GYM); // mutate the caller's set after construction

		assertEquals(Set.of(Amenity.WIFI), property.getAmenities());
	}

	@Test
	void shouldExposeUnmodifiableAmenities() {
		Property property = validProperty();
		assertThrows(UnsupportedOperationException.class, () -> property.getAmenities().add(Amenity.SPA));
	}

	// --- Update -------------------------------------------------------------

	@Test
	void shouldUpdateEditableFields() {
		Property property = validProperty();
		Location newLocation = new Location("2 Residency Road", "Mysuru", "Karnataka", "India", "570001");

		property.update("  Updated Hotel  ", "New description", newLocation, Set.of(Amenity.GYM));

		assertEquals("Updated Hotel", property.getName());
		assertEquals("New description", property.getDescription());
		assertEquals(newLocation, property.getLocation());
		assertEquals(Set.of(Amenity.GYM), property.getAmenities());
	}

	@Test
	void shouldRejectBlankNameOnUpdate() {
		Property property = validProperty();
		assertThrows(IllegalArgumentException.class, () -> property.update("   ", "d", location(), Set.of()));
	}

	@Test
	void shouldRejectNullLocationOnUpdate() {
		Property property = validProperty();
		assertThrows(IllegalArgumentException.class, () -> property.update("Name", "d", null, Set.of()));
	}

	@Test
	void shouldRejectNameOverMaxLengthOnUpdate() {
		Property property = validProperty();
		assertThrows(IllegalArgumentException.class,
				() -> property.update("x".repeat(151), "d", location(), Set.of()));
	}

	@Test
	void shouldRejectDescriptionOverMaxLengthOnUpdate() {
		Property property = validProperty();
		assertThrows(IllegalArgumentException.class,
				() -> property.update("Updated", "x".repeat(2001), location(), Set.of()));
	}

	@Test
	void failedUpdateLeavesObjectUnchanged() {
		Property property = validProperty();

		assertThrows(IllegalArgumentException.class,
				() -> property.update("Updated", "d", null, Set.of(Amenity.GYM)));

		assertEquals("Sunrise Hotel", property.getName());
		assertEquals("A nice place", property.getDescription());
		assertEquals(location(), property.getLocation());
		assertEquals(Set.of(Amenity.WIFI, Amenity.PARKING), property.getAmenities());
	}

	@Test
	void shouldNotChangeOwnerIdOrStatusOnUpdate() {
		Property property = new Property(OWNER_ID, "Sunrise Hotel", "d", location(), Set.of(),
				PropertyStatus.INACTIVE);

		property.update("Updated", "d", location(), Set.of(Amenity.WIFI));

		assertEquals(OWNER_ID, property.getOwnerId());
		assertEquals(PropertyStatus.INACTIVE, property.getStatus());
	}

	@Test
	void shouldTreatNullAmenitiesAsEmptyOnUpdate() {
		Property property = validProperty();
		property.update("Updated", "d", location(), null);
		assertTrue(property.getAmenities().isEmpty());
	}

	@Test
	void shouldDefensivelyCopyAmenitiesOnUpdate() {
		Property property = validProperty();
		Set<Amenity> source = new HashSet<>();
		source.add(Amenity.WIFI);

		property.update("Updated", "d", location(), source);
		source.add(Amenity.GYM);

		assertEquals(Set.of(Amenity.WIFI), property.getAmenities());
	}

	@Test
	void shouldExposeUnmodifiableAmenitiesAfterUpdate() {
		Property property = validProperty();
		property.update("Updated", "d", location(), Set.of(Amenity.WIFI));
		assertThrows(UnsupportedOperationException.class, () -> property.getAmenities().add(Amenity.SPA));
	}

	// --- Activation / deactivation ------------------------------------------

	@Test
	void shouldActivateProperty() {
		Property property = new Property(OWNER_ID, "Sunrise Hotel", "d", location(), Set.of(),
				PropertyStatus.INACTIVE);
		property.activate();
		assertEquals(PropertyStatus.ACTIVE, property.getStatus());
	}

	@Test
	void repeatedActivationIsANoOp() {
		Property property = validProperty(); // defaults to ACTIVE
		property.activate();
		assertEquals(PropertyStatus.ACTIVE, property.getStatus());
	}

	@Test
	void shouldDeactivateProperty() {
		Property property = validProperty();
		property.deactivate();
		assertEquals(PropertyStatus.INACTIVE, property.getStatus());
	}

	@Test
	void repeatedDeactivationIsANoOp() {
		Property property = new Property(OWNER_ID, "Sunrise Hotel", "d", location(), Set.of(),
				PropertyStatus.INACTIVE);
		property.deactivate();
		assertEquals(PropertyStatus.INACTIVE, property.getStatus());
	}

	@Test
	void statusChangesLeaveOtherFieldsUnchanged() {
		Property property = new Property(OWNER_ID, "Sunrise Hotel", "A nice place", location(),
				Set.of(Amenity.WIFI, Amenity.PARKING));

		property.deactivate();
		property.activate();

		assertEquals(OWNER_ID, property.getOwnerId());
		assertEquals("Sunrise Hotel", property.getName());
		assertEquals("A nice place", property.getDescription());
		assertEquals(location(), property.getLocation());
		assertEquals(Set.of(Amenity.WIFI, Amenity.PARKING), property.getAmenities());
	}
}
