package com.rupeek.hotelbooking.property.dto;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.rupeek.hotelbooking.domain.common.Amenity;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

class CreatePropertyRequestTest {

	private static final UUID OWNER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");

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

	private static LocationRequest location() {
		return new LocationRequest("1 MG Road", "Bengaluru", "Karnataka", "India", "560001");
	}

	private static boolean hasViolationOn(Object target, String propertyPath) {
		return validator.validate(target).stream()
				.anyMatch(violation -> violation.getPropertyPath().toString().equals(propertyPath));
	}

	@Test
	void validRequestHasNoViolations() {
		CreatePropertyRequest request = new CreatePropertyRequest(OWNER_ID, "Sunrise Hotel", "A nice place",
				location(), Set.of(Amenity.WIFI));
		assertTrue(validator.validate(request).isEmpty());
	}

	@Test
	void nullOwnerIdIsRejected() {
		CreatePropertyRequest request = new CreatePropertyRequest(null, "Sunrise Hotel", null, location(), Set.of());
		assertTrue(hasViolationOn(request, "ownerId"));
	}

	@Test
	void blankNameIsRejected() {
		CreatePropertyRequest request = new CreatePropertyRequest(OWNER_ID, "   ", null, location(), Set.of());
		assertTrue(hasViolationOn(request, "name"));
	}

	@Test
	void nameLongerThan150IsRejected() {
		CreatePropertyRequest request = new CreatePropertyRequest(OWNER_ID, "x".repeat(151), null, location(),
				Set.of());
		assertTrue(hasViolationOn(request, "name"));
	}

	@Test
	void nameAtMaxLengthIsAccepted() {
		CreatePropertyRequest request = new CreatePropertyRequest(OWNER_ID, "x".repeat(150), null, location(),
				Set.of());
		assertTrue(validator.validate(request).isEmpty());
	}

	@Test
	void descriptionLongerThan2000IsRejected() {
		CreatePropertyRequest request = new CreatePropertyRequest(OWNER_ID, "Sunrise Hotel", "x".repeat(2001),
				location(), Set.of());
		assertTrue(hasViolationOn(request, "description"));
	}

	@Test
	void nullLocationIsRejected() {
		CreatePropertyRequest request = new CreatePropertyRequest(OWNER_ID, "Sunrise Hotel", null, null, Set.of());
		assertTrue(hasViolationOn(request, "location"));
	}

	@Test
	void blankFieldWithinLocationIsRejected() {
		LocationRequest badLocation = new LocationRequest("  ", "Bengaluru", "Karnataka", "India", "560001");
		CreatePropertyRequest request = new CreatePropertyRequest(OWNER_ID, "Sunrise Hotel", null, badLocation,
				Set.of());
		assertTrue(hasViolationOn(request, "location.addressLine"));
	}

	@Test
	void nullAmenitiesAreAcceptedAndNormalizedToEmptySet() {
		CreatePropertyRequest request = new CreatePropertyRequest(OWNER_ID, "Sunrise Hotel", null, location(), null);
		assertTrue(validator.validate(request).isEmpty());
		assertTrue(request.amenities().isEmpty());
	}

	@Test
	void amenitiesAreDefensivelyCopied() {
		Set<Amenity> source = new java.util.HashSet<>();
		source.add(Amenity.WIFI);

		CreatePropertyRequest request = new CreatePropertyRequest(OWNER_ID, "Sunrise Hotel", null, location(), source);
		source.add(Amenity.GYM);

		assertFalse(request.amenities().contains(Amenity.GYM));
	}

	@Test
	void amenitiesAreUnmodifiable() {
		CreatePropertyRequest request = new CreatePropertyRequest(
				OWNER_ID, "Sunrise Hotel", null, location(), Set.of(Amenity.WIFI)
		);

		assertThrows(
				UnsupportedOperationException.class,
				() -> request.amenities().add(Amenity.GYM)
		);
	}

}
