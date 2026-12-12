package com.rupeek.hotelbooking.owner;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

class OwnerTest {

	private static final String VALID_PHONE = "+919876543210";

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

	private static Owner validOwner() {
		return new Owner("Jane Doe", "jane.doe@example.com", VALID_PHONE);
	}

	// --- Valid creation -----------------------------------------------------

	@Test
	void shouldCreateValidOwner() {
		Owner owner = validOwner();
		assertEquals("Jane Doe", owner.getName());
		assertEquals("jane.doe@example.com", owner.getEmail());
		assertEquals(VALID_PHONE, owner.getPhone());
	}

	@Test
	void validOwnerHasNoBeanValidationViolations() {
		assertTrue(validator.validate(validOwner()).isEmpty());
	}

	// --- Name ---------------------------------------------------------------

	@Test
	void shouldTrimName() {
		assertEquals("Jane Doe", new Owner("  Jane Doe  ", "jane@example.com", VALID_PHONE).getName());
	}

	@Test
	void shouldRejectNullOrBlankName() {
		assertThrows(IllegalArgumentException.class, () -> new Owner(null, "jane@example.com", VALID_PHONE));
		assertThrows(IllegalArgumentException.class, () -> new Owner("", "jane@example.com", VALID_PHONE));
		assertThrows(IllegalArgumentException.class, () -> new Owner("   ", "jane@example.com", VALID_PHONE));
	}

	// --- Email --------------------------------------------------------------

	@Test
	void shouldTrimAndLowercaseEmail() {
		assertEquals("jane@example.com", new Owner("Jane", "  Jane@Example.COM  ", VALID_PHONE).getEmail());
	}

	@Test
	void shouldRejectNullOrBlankEmail() {
		assertThrows(IllegalArgumentException.class, () -> new Owner("Jane", null, VALID_PHONE));
		assertThrows(IllegalArgumentException.class, () -> new Owner("Jane", "   ", VALID_PHONE));
	}

	@Test
	void shouldRejectInvalidEmailViaBeanValidation() {
		Owner owner = new Owner("Jane", "not-an-email", VALID_PHONE);
		assertFalse(validator.validate(owner).isEmpty());
	}

	// --- Phone (strict E.164) -----------------------------------------------

	@Test
	void shouldAcceptCanonicalE164PhoneNumbers() {
		assertEquals("+919876543210", new Owner("Jane", "jane@example.com", "+919876543210").getPhone());
		assertEquals("+14155552671", new Owner("Jane", "jane@example.com", "+14155552671").getPhone());
		assertEquals("+447911123456", new Owner("Jane", "jane@example.com", "+447911123456").getPhone());
	}

	@Test
	void shouldStoreCanonicalPhoneUnchanged() {
		String canonical = "+14155552671";
		assertEquals(canonical, new Owner("Jane", "jane@example.com", canonical).getPhone());
	}

	@Test
	void shouldAcceptBoundaryDigitCounts() {
		// 1 digit after '+' and 15 digits after '+' are both valid.
		assertDoesNotThrow(() -> new Owner("Jane", "jane@example.com", "+1"));
		assertDoesNotThrow(() -> new Owner("Jane", "jane@example.com", "+123456789012345"));
	}

	@Test
	void shouldRejectPhoneWithoutLeadingPlus() {
		assertThrows(IllegalArgumentException.class, () -> new Owner("Jane", "jane@example.com", "9876543210"));
	}

	@Test
	void shouldRejectPhoneContainingSpaces() {
		assertThrows(IllegalArgumentException.class, () -> new Owner("Jane", "jane@example.com", "+91 9876543210"));
	}

	@Test
	void shouldRejectPhoneContainingHyphens() {
		assertThrows(IllegalArgumentException.class, () -> new Owner("Jane", "jane@example.com", "+91-9876543210"));
	}

	@Test
	void shouldRejectPhoneContainingParentheses() {
		assertThrows(IllegalArgumentException.class, () -> new Owner("Jane", "jane@example.com", "+91(9876543210)"));
	}

	@Test
	void shouldRejectPhoneWithNoDigitsAfterPlus() {
		assertThrows(IllegalArgumentException.class, () -> new Owner("Jane", "jane@example.com", "+"));
	}

	@Test
	void shouldRejectPhoneWithMoreThanFifteenDigits() {
		assertThrows(IllegalArgumentException.class, () -> new Owner("Jane", "jane@example.com", "+1234567890123456"));
	}

	@Test
	void shouldRejectNullOrBlankPhone() {
		assertThrows(IllegalArgumentException.class, () -> new Owner("Jane", "jane@example.com", null));
		assertThrows(IllegalArgumentException.class, () -> new Owner("Jane", "jane@example.com", ""));
		assertThrows(IllegalArgumentException.class, () -> new Owner("Jane", "jane@example.com", "   "));
	}
}
