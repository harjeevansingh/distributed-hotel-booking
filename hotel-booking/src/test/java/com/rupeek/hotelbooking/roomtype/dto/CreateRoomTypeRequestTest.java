package com.rupeek.hotelbooking.roomtype.dto;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.rupeek.hotelbooking.domain.common.Amenity;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

class CreateRoomTypeRequestTest {

	private static final UUID PROPERTY_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

	private static ValidatorFactory validatorFactory;
	private static Validator validator;

	@BeforeAll
	static void setUpValidator() {
		validatorFactory = Validation.buildDefaultValidatorFactory();
		validator = validatorFactory.getValidator();
	}

	@AfterAll
	static void tearDownValidator() {
		validatorFactory.close();
	}

	private static CreateRoomTypeRequest request(String name, String description, Integer totalRooms,
			Integer maxOccupancy, BigDecimal pricePerNight, Set<Amenity> amenities) {
		return new CreateRoomTypeRequest(PROPERTY_ID, name, description, totalRooms, maxOccupancy, pricePerNight,
				amenities);
	}

	private static boolean hasViolationOn(Object target, String propertyPath) {
		return validator.validate(target).stream()
				.anyMatch(violation -> violation.getPropertyPath().toString().equals(propertyPath));
	}

	@Test
	void validRequestHasNoViolations() {
		CreateRoomTypeRequest request = request("Deluxe", "A spacious room", 10, 2,
				new BigDecimal("1500.00"), Set.of(Amenity.WIFI));
		assertTrue(validator.validate(request).isEmpty());
	}

	@Test
	void nullPropertyIdIsRejected() {
		CreateRoomTypeRequest request = new CreateRoomTypeRequest(null, "Deluxe", null, 10, 2,
				new BigDecimal("1500.00"), Set.of());
		assertTrue(hasViolationOn(request, "propertyId"));
	}

	@Test
	void blankNameIsRejected() {
		assertTrue(hasViolationOn(request("   ", null, 10, 2, new BigDecimal("1500.00"), Set.of()), "name"));
	}

	@Test
	void nameLongerThan150IsRejected() {
		assertTrue(hasViolationOn(request("x".repeat(151), null, 10, 2, new BigDecimal("1500.00"), Set.of()), "name"));
	}

	@Test
	void nameAtMaxLengthIsAccepted() {
		assertTrue(validator.validate(request("x".repeat(150), null, 10, 2, new BigDecimal("1500.00"), Set.of()))
				.isEmpty());
	}

	@Test
	void descriptionLongerThan2000IsRejected() {
		assertTrue(hasViolationOn(request("Deluxe", "x".repeat(2001), 10, 2, new BigDecimal("1500.00"), Set.of()),
				"description"));
	}

	@Test
	void nullTotalRoomsIsRejected() {
		assertTrue(hasViolationOn(request("Deluxe", null, null, 2, new BigDecimal("1500.00"), Set.of()), "totalRooms"));
	}

	@Test
	void zeroTotalRoomsIsRejected() {
		assertTrue(hasViolationOn(request("Deluxe", null, 0, 2, new BigDecimal("1500.00"), Set.of()), "totalRooms"));
	}

	@Test
	void negativeTotalRoomsIsRejected() {
		assertTrue(hasViolationOn(request("Deluxe", null, -1, 2, new BigDecimal("1500.00"), Set.of()), "totalRooms"));
	}

	@Test
	void nullMaxOccupancyIsRejected() {
		assertTrue(hasViolationOn(request("Deluxe", null, 10, null, new BigDecimal("1500.00"), Set.of()),
				"maxOccupancy"));
	}

	@Test
	void zeroMaxOccupancyIsRejected() {
		assertTrue(hasViolationOn(request("Deluxe", null, 10, 0, new BigDecimal("1500.00"), Set.of()), "maxOccupancy"));
	}

	@Test
	void negativeMaxOccupancyIsRejected() {
		assertTrue(hasViolationOn(request("Deluxe", null, 10, -1, new BigDecimal("1500.00"), Set.of()), "maxOccupancy"));
	}

	@Test
	void nullPriceIsRejected() {
		assertTrue(hasViolationOn(request("Deluxe", null, 10, 2, null, Set.of()), "pricePerNight"));
	}

	@Test
	void priceBelowMinimumIsRejected() {
		assertTrue(hasViolationOn(request("Deluxe", null, 10, 2, new BigDecimal("0.00"), Set.of()), "pricePerNight"));
	}

	@Test
	void nullAmenitiesAreAcceptedAndNormalizedToEmptySet() {
		CreateRoomTypeRequest request = request("Deluxe", null, 10, 2, new BigDecimal("1500.00"), null);
		assertTrue(validator.validate(request).isEmpty());
		assertTrue(request.amenities().isEmpty());
	}

	@Test
	void emptyAmenitiesAreNormalizedToEmptySet() {
		CreateRoomTypeRequest request = request("Deluxe", null, 10, 2, new BigDecimal("1500.00"), Set.of());
		assertTrue(request.amenities().isEmpty());
	}

	@Test
	void amenitiesAreDefensivelyCopied() {
		Set<Amenity> source = new HashSet<>();
		source.add(Amenity.WIFI);

		CreateRoomTypeRequest request = request("Deluxe", null, 10, 2, new BigDecimal("1500.00"), source);
		source.add(Amenity.GYM);

		assertFalse(request.amenities().contains(Amenity.GYM));
	}

	@Test
	void amenitiesAreUnmodifiable() {
		CreateRoomTypeRequest request = request("Deluxe", null, 10, 2, new BigDecimal("1500.00"),
				Set.of(Amenity.WIFI));

		assertThrows(
				UnsupportedOperationException.class,
				() -> request.amenities().add(Amenity.GYM)
		);
	}
}
