package com.rupeek.hotelbooking.roomtype;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.rupeek.hotelbooking.domain.common.Amenity;
import com.rupeek.hotelbooking.domain.common.Money;

class RoomTypeTest {

	private static final UUID PROPERTY_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");

	private static Money price(String value) {
		return Money.of(new BigDecimal(value));
	}

	private static RoomType validRoomType() {
		return new RoomType(PROPERTY_ID, "Deluxe Room", "Spacious room", 10, 2, price("2500.00"),
				Set.of(Amenity.WIFI, Amenity.AIR_CONDITIONING));
	}

	// --- Valid construction -------------------------------------------------

	@Test
	void shouldCreateValidRoomType() {
		RoomType roomType = validRoomType();
		assertEquals(PROPERTY_ID, roomType.getPropertyId());
		assertEquals("Deluxe Room", roomType.getName());
		assertEquals("Spacious room", roomType.getDescription());
		assertEquals(10, roomType.getTotalRooms());
		assertEquals(2, roomType.getMaxOccupancy());
		assertEquals(price("2500.00"), roomType.getPricePerNight());
		assertTrue(roomType.getAmenities().contains(Amenity.WIFI));
	}

	// --- Status -------------------------------------------------------------

	@Test
	void shouldDefaultStatusToActive() {
		assertEquals(RoomTypeStatus.ACTIVE, validRoomType().getStatus());
	}

	@Test
	void shouldAllowExplicitStatus() {
		RoomType roomType = new RoomType(PROPERTY_ID, "Deluxe Room", null, 10, 2, price("2500.00"), Set.of(),
				RoomTypeStatus.INACTIVE);
		assertEquals(RoomTypeStatus.INACTIVE, roomType.getStatus());
	}

	@Test
	void shouldRejectNullStatus() {
		assertThrows(IllegalArgumentException.class,
				() -> new RoomType(PROPERTY_ID, "Deluxe Room", null, 10, 2, price("2500.00"), Set.of(), null));
	}

	// --- propertyId ---------------------------------------------------------

	@Test
	void shouldRejectNullPropertyId() {
		assertThrows(IllegalArgumentException.class,
				() -> new RoomType(null, "Deluxe Room", null, 10, 2, price("2500.00"), Set.of()));
	}

	// --- Name ---------------------------------------------------------------

	@Test
	void shouldRejectNullOrBlankName() {
		assertThrows(IllegalArgumentException.class,
				() -> new RoomType(PROPERTY_ID, null, null, 10, 2, price("2500.00"), Set.of()));
		assertThrows(IllegalArgumentException.class,
				() -> new RoomType(PROPERTY_ID, "   ", null, 10, 2, price("2500.00"), Set.of()));
	}

	@Test
	void shouldStripName() {
		assertEquals("Deluxe Room",
				new RoomType(PROPERTY_ID, "  Deluxe Room  ", null, 10, 2, price("2500.00"), Set.of()).getName());
	}

	@Test
	void shouldAcceptNameAtMaxLength() {
		String name = "x".repeat(150);
		assertEquals(name, new RoomType(PROPERTY_ID, name, null, 10, 2, price("2500.00"), Set.of()).getName());
	}

	@Test
	void shouldRejectNameOverMaxLength() {
		assertThrows(IllegalArgumentException.class,
				() -> new RoomType(PROPERTY_ID, "x".repeat(151), null, 10, 2, price("2500.00"), Set.of()));
	}

	// --- Description --------------------------------------------------------

	@Test
	void shouldAllowNullDescription() {
		RoomType roomType = new RoomType(PROPERTY_ID, "Deluxe Room", null, 10, 2, price("2500.00"), Set.of());
		assertEquals(null, roomType.getDescription());
	}

	@Test
	void shouldAcceptDescriptionAtMaxLength() {
		String description = "x".repeat(2000);
		assertEquals(description,
				new RoomType(PROPERTY_ID, "Deluxe Room", description, 10, 2, price("2500.00"), Set.of())
						.getDescription());
	}

	@Test
	void shouldRejectDescriptionOverMaxLength() {
		assertThrows(IllegalArgumentException.class,
				() -> new RoomType(PROPERTY_ID, "Deluxe Room", "x".repeat(2001), 10, 2, price("2500.00"),
						Set.of()));
	}

	// --- Counts -------------------------------------------------------------

	@Test
	void shouldRejectNonPositiveTotalRooms() {
		assertThrows(IllegalArgumentException.class,
				() -> new RoomType(PROPERTY_ID, "Deluxe Room", null, 0, 2, price("2500.00"), Set.of()));
		assertThrows(IllegalArgumentException.class,
				() -> new RoomType(PROPERTY_ID, "Deluxe Room", null, -1, 2, price("2500.00"), Set.of()));
	}

	@Test
	void shouldRejectNonPositiveMaxOccupancy() {
		assertThrows(IllegalArgumentException.class,
				() -> new RoomType(PROPERTY_ID, "Deluxe Room", null, 10, 0, price("2500.00"), Set.of()));
		assertThrows(IllegalArgumentException.class,
				() -> new RoomType(PROPERTY_ID, "Deluxe Room", null, 10, -2, price("2500.00"), Set.of()));
	}

	// --- Price --------------------------------------------------------------

	@Test
	void shouldRejectNullPrice() {
		assertThrows(IllegalArgumentException.class,
				() -> new RoomType(PROPERTY_ID, "Deluxe Room", null, 10, 2, null, Set.of()));
	}

	@Test
	void shouldRejectZeroPrice() {
		assertThrows(IllegalArgumentException.class,
				() -> new RoomType(PROPERTY_ID, "Deluxe Room", null, 10, 2, price("0.00"), Set.of()));
	}

	@Test
	void negativePriceCannotBeConstructed() {
		// A negative price is impossible by construction: Money rejects it upstream.
		assertThrows(IllegalArgumentException.class, () -> price("-1.00"));
	}

	// --- Amenities ----------------------------------------------------------

	@Test
	void shouldAllowNullAmenities() {
		RoomType roomType = new RoomType(PROPERTY_ID, "Deluxe Room", null, 10, 2, price("2500.00"), null);
		assertTrue(roomType.getAmenities().isEmpty());
	}

	@Test
	void shouldAllowEmptyAmenities() {
		RoomType roomType = new RoomType(PROPERTY_ID, "Deluxe Room", null, 10, 2, price("2500.00"), Set.of());
		assertTrue(roomType.getAmenities().isEmpty());
	}

	@Test
	void shouldDefensivelyCopyAmenities() {
		Set<Amenity> source = new HashSet<>();
		source.add(Amenity.WIFI);

		RoomType roomType = new RoomType(PROPERTY_ID, "Deluxe Room", null, 10, 2, price("2500.00"), source);
		source.add(Amenity.GYM);

		assertEquals(Set.of(Amenity.WIFI), roomType.getAmenities());
		assertFalse(roomType.getAmenities().contains(Amenity.GYM));
	}

	@Test
	void shouldExposeUnmodifiableAmenities() {
		RoomType roomType = validRoomType();
		assertThrows(UnsupportedOperationException.class, () -> roomType.getAmenities().add(Amenity.SPA));
	}

	// --- Lifecycle ----------------------------------------------------------

	@Test
	void shouldActivateAndDeactivate() {
		RoomType roomType = new RoomType(PROPERTY_ID, "Deluxe Room", null, 10, 2, price("2500.00"), Set.of(),
				RoomTypeStatus.INACTIVE);

		roomType.activate();
		assertEquals(RoomTypeStatus.ACTIVE, roomType.getStatus());

		roomType.deactivate();
		assertEquals(RoomTypeStatus.INACTIVE, roomType.getStatus());
	}

	@Test
	void repeatedActivationIsANoOp() {
		RoomType roomType = validRoomType(); // defaults to ACTIVE
		roomType.activate();
		assertEquals(RoomTypeStatus.ACTIVE, roomType.getStatus());
	}

	@Test
	void repeatedDeactivationIsANoOp() {
		RoomType roomType = new RoomType(PROPERTY_ID, "Deluxe Room", null, 10, 2, price("2500.00"), Set.of(),
				RoomTypeStatus.INACTIVE);
		roomType.deactivate();
		assertEquals(RoomTypeStatus.INACTIVE, roomType.getStatus());
	}

	@Test
	void lifecycleChangesLeaveOtherFieldsUnchanged() {
		RoomType roomType = validRoomType();

		roomType.deactivate();
		roomType.activate();

		assertEquals(PROPERTY_ID, roomType.getPropertyId());
		assertEquals("Deluxe Room", roomType.getName());
		assertEquals("Spacious room", roomType.getDescription());
		assertEquals(10, roomType.getTotalRooms());
		assertEquals(2, roomType.getMaxOccupancy());
		assertEquals(price("2500.00"), roomType.getPricePerNight());
		assertEquals(Set.of(Amenity.WIFI, Amenity.AIR_CONDITIONING), roomType.getAmenities());
	}

	// --- Update -------------------------------------------------------------

	@Test
	void shouldUpdateEveryEditableField() {
		RoomType roomType = validRoomType();

		roomType.update("Suite", "Updated description", 20, 4, price("3000.00"), Set.of(Amenity.GYM));

		assertEquals("Suite", roomType.getName());
		assertEquals("Updated description", roomType.getDescription());
		assertEquals(20, roomType.getTotalRooms());
		assertEquals(4, roomType.getMaxOccupancy());
		assertEquals(price("3000.00"), roomType.getPricePerNight());
		assertEquals(Set.of(Amenity.GYM), roomType.getAmenities());
	}

	@Test
	void shouldTrimNameAndPreserveCasingOnUpdate() {
		RoomType roomType = validRoomType();

		roomType.update("  DeLuxe Suite  ", null, 10, 2, price("2500.00"), Set.of());

		assertEquals("DeLuxe Suite", roomType.getName());
	}

	@Test
	void shouldAllowNullDescriptionOnUpdate() {
		RoomType roomType = validRoomType();

		roomType.update("Suite", null, 10, 2, price("2500.00"), Set.of());

		assertNull(roomType.getDescription());
	}

	@Test
	void shouldAllowNullAndEmptyAmenitiesOnUpdate() {
		RoomType roomType = validRoomType();

		roomType.update("Suite", null, 10, 2, price("2500.00"), null);
		assertTrue(roomType.getAmenities().isEmpty());

		roomType.update("Suite", null, 10, 2, price("2500.00"), Set.of());
		assertTrue(roomType.getAmenities().isEmpty());
	}

	@Test
	void shouldDefensivelyCopyAmenitiesOnUpdate() {
		RoomType roomType = validRoomType();
		Set<Amenity> source = new HashSet<>();
		source.add(Amenity.WIFI);

		roomType.update("Suite", null, 10, 2, price("2500.00"), source);
		source.add(Amenity.GYM);

		assertEquals(Set.of(Amenity.WIFI), roomType.getAmenities());
		assertThrows(UnsupportedOperationException.class, () -> roomType.getAmenities().add(Amenity.SPA));
	}

	@Test
	void shouldRejectInvalidUpdateArguments() {
		assertThrows(IllegalArgumentException.class,
				() -> validRoomType().update("  ", null, 10, 2, price("2500.00"), Set.of()));
		assertThrows(IllegalArgumentException.class,
				() -> validRoomType().update("x".repeat(151), null, 10, 2, price("2500.00"), Set.of()));
		assertThrows(IllegalArgumentException.class,
				() -> validRoomType().update("Suite", "x".repeat(2001), 10, 2, price("2500.00"), Set.of()));
		assertThrows(IllegalArgumentException.class,
				() -> validRoomType().update("Suite", null, 0, 2, price("2500.00"), Set.of()));
		assertThrows(IllegalArgumentException.class,
				() -> validRoomType().update("Suite", null, 10, 0, price("2500.00"), Set.of()));
		assertThrows(IllegalArgumentException.class,
				() -> validRoomType().update("Suite", null, 10, 2, null, Set.of()));
		assertThrows(IllegalArgumentException.class,
				() -> validRoomType().update("Suite", null, 10, 2, price("0.00"), Set.of()));
	}

	@Test
	void failedUpdateLeavesAllOriginalFieldsUnchanged() {
		RoomType roomType = validRoomType();

		// Invalid maxOccupancy fails after the other arguments are already valid.
		assertThrows(IllegalArgumentException.class,
				() -> roomType.update("Renamed", "Renamed description", 99, 0, price("9999.00"), Set.of(Amenity.GYM)));

		assertEquals("Deluxe Room", roomType.getName());
		assertEquals("Spacious room", roomType.getDescription());
		assertEquals(10, roomType.getTotalRooms());
		assertEquals(2, roomType.getMaxOccupancy());
		assertEquals(price("2500.00"), roomType.getPricePerNight());
		assertEquals(Set.of(Amenity.WIFI, Amenity.AIR_CONDITIONING), roomType.getAmenities());
	}

	@Test
	void failedUpdateWithBlankNameLeavesFieldsUnchanged() {
		RoomType roomType = validRoomType();

		assertThrows(IllegalArgumentException.class,
				() -> roomType.update("   ", null, 99, 9, price("9999.00"), Set.of(Amenity.GYM)));

		assertEquals("Deluxe Room", roomType.getName());
		assertEquals("Spacious room", roomType.getDescription());
		assertEquals(10, roomType.getTotalRooms());
		assertEquals(2, roomType.getMaxOccupancy());
		assertEquals(price("2500.00"), roomType.getPricePerNight());
		assertEquals(Set.of(Amenity.WIFI, Amenity.AIR_CONDITIONING), roomType.getAmenities());
	}

	@Test
	void updateLeavesPropertyIdAndStatusUnchanged() {
		RoomType roomType = new RoomType(PROPERTY_ID, "Deluxe Room", "d", 10, 2, price("2500.00"), Set.of(),
				RoomTypeStatus.INACTIVE);

		roomType.update("Suite", "x", 5, 2, price("1000.00"), Set.of());

		assertEquals(PROPERTY_ID, roomType.getPropertyId());
		assertEquals(RoomTypeStatus.INACTIVE, roomType.getStatus());
	}

	@Test
	void updateLeavesIdentityAndAuditFieldsUnchanged() {
		RoomType roomType = validRoomType(); // not persisted, so identity/audit fields are null

		roomType.update("Suite", null, 5, 2, price("1000.00"), Set.of());

		assertNull(roomType.getId());
		assertNull(roomType.getCreatedAt());
		assertNull(roomType.getUpdatedAt());
	}
}
