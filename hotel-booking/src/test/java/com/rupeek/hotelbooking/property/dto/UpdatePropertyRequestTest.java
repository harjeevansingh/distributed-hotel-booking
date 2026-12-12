package com.rupeek.hotelbooking.property.dto;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.rupeek.hotelbooking.domain.common.Amenity;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

class UpdatePropertyRequestTest {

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
		UpdatePropertyRequest request = new UpdatePropertyRequest("Sunrise Hotel", "A nice place", location(),
				Set.of(Amenity.WIFI));
		assertTrue(validator.validate(request).isEmpty());
	}

	@Test
	void blankNameIsRejected() {
		UpdatePropertyRequest request = new UpdatePropertyRequest("   ", null, location(), Set.of());
		assertTrue(hasViolationOn(request, "name"));
	}

	@Test
	void nameLongerThan150IsRejected() {
		UpdatePropertyRequest request = new UpdatePropertyRequest("x".repeat(151), null, location(), Set.of());
		assertTrue(hasViolationOn(request, "name"));
	}

	@Test
	void nameAtMaxLengthIsAccepted() {
		UpdatePropertyRequest request = new UpdatePropertyRequest("x".repeat(150), null, location(), Set.of());
		assertTrue(validator.validate(request).isEmpty());
	}

	@Test
	void descriptionLongerThan2000IsRejected() {
		UpdatePropertyRequest request = new UpdatePropertyRequest("Sunrise Hotel", "x".repeat(2001), location(),
				Set.of());
		assertTrue(hasViolationOn(request, "description"));
	}

	@Test
	void nullLocationIsRejected() {
		UpdatePropertyRequest request = new UpdatePropertyRequest("Sunrise Hotel", null, null, Set.of());
		assertTrue(hasViolationOn(request, "location"));
	}

	@Test
	void blankFieldWithinLocationIsRejected() {
		LocationRequest badLocation = new LocationRequest("  ", "Bengaluru", "Karnataka", "India", "560001");
		UpdatePropertyRequest request = new UpdatePropertyRequest("Sunrise Hotel", null, badLocation, Set.of());
		assertTrue(hasViolationOn(request, "location.addressLine"));
	}

	@Test
	void nullAmenitiesAreAcceptedAndNormalizedToEmptySet() {
		UpdatePropertyRequest request = new UpdatePropertyRequest("Sunrise Hotel", null, location(), null);
		assertTrue(validator.validate(request).isEmpty());
		assertTrue(request.amenities().isEmpty());
	}

	@Test
	void amenitiesAreDefensivelyCopied() {
		Set<Amenity> source = new HashSet<>();
		source.add(Amenity.WIFI);

		UpdatePropertyRequest request = new UpdatePropertyRequest("Sunrise Hotel", null, location(), source);
		source.add(Amenity.GYM);

		assertFalse(request.amenities().contains(Amenity.GYM));
	}

	@Test
	void amenitiesAreUnmodifiable() {
		UpdatePropertyRequest request = new UpdatePropertyRequest("Sunrise Hotel", null, location(),
				Set.of(Amenity.WIFI));
		assertThrows(UnsupportedOperationException.class, () -> request.amenities().add(Amenity.GYM));
	}
}
