package com.rupeek.hotelbooking.domain.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class LocationTest {

	private static Location validLocation() {
		return new Location("221B Baker Street", "Bengaluru", "Karnataka", "India", "560001");
	}

	// --- Valid construction -------------------------------------------------

	@Test
	void shouldConstructWithValidFields() {
		Location location = validLocation();
		assertEquals("221B Baker Street", location.addressLine());
		assertEquals("Bengaluru", location.city());
		assertEquals("Karnataka", location.state());
		assertEquals("India", location.country());
		assertEquals("560001", location.postalCode());
	}

	// --- Validation ---------------------------------------------------------

	@Test
	void shouldRejectNullFields() {
		assertThrows(IllegalArgumentException.class,
				() -> new Location(null, "Bengaluru", "Karnataka", "India", "560001"));
		assertThrows(IllegalArgumentException.class,
				() -> new Location("221B Baker Street", null, "Karnataka", "India", "560001"));
		assertThrows(IllegalArgumentException.class,
				() -> new Location("221B Baker Street", "Bengaluru", null, "India", "560001"));
		assertThrows(IllegalArgumentException.class,
				() -> new Location("221B Baker Street", "Bengaluru", "Karnataka", null, "560001"));
		assertThrows(IllegalArgumentException.class,
				() -> new Location("221B Baker Street", "Bengaluru", "Karnataka", "India", null));
	}

	@Test
	void shouldRejectBlankFields() {
		assertThrows(IllegalArgumentException.class,
				() -> new Location("  ", "Bengaluru", "Karnataka", "India", "560001"));
		assertThrows(IllegalArgumentException.class,
				() -> new Location("221B Baker Street", "", "Karnataka", "India", "560001"));
	}

	// --- Normalization & equality ------------------------------------------

	@Test
	void shouldStripSurroundingWhitespace() {
		Location location = new Location("  221B Baker Street  ", "Bengaluru", "Karnataka", "India", "560001");
		assertEquals("221B Baker Street", location.addressLine());
	}

	@Test
	void shouldBeEqualForSameFields() {
		Location a = validLocation();
		Location b = new Location("221B Baker Street", "Bengaluru", "Karnataka", "India", "560001");
		assertEquals(a, b);
		assertEquals(a.hashCode(), b.hashCode());
	}

	@Test
	void shouldNotBeEqualForDifferentFields() {
		Location a = validLocation();
		Location b = new Location("221B Baker Street", "Mumbai", "Karnataka", "India", "560001");
		assertNotEquals(a, b);
	}
}
