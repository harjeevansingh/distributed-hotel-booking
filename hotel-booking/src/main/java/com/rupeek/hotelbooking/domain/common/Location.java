package com.rupeek.hotelbooking.domain.common;

/**
 * Immutable value object describing a physical address.
 *
 * <p>As a record this type gets value-based {@code equals}, {@code hashCode}
 * and {@code toString} for free. Every component is required: a {@code Location}
 * cannot be constructed with a null or blank field.
 */
public record Location(
		String addressLine,
		String city,
		String state,
		String country,
		String postalCode) {

	/**
	 * Compact canonical constructor: rejects null/blank fields and strips
	 * surrounding whitespace so that two addresses differing only by padding
	 * are considered equal.
	 */
	public Location {
		addressLine = requireNonBlank(addressLine, "addressLine");
		city = requireNonBlank(city, "city");
		state = requireNonBlank(state, "state");
		country = requireNonBlank(country, "country");
		postalCode = requireNonBlank(postalCode, "postalCode");
	}

	private static String requireNonBlank(String value, String field) {
		if (value == null) {
			throw new IllegalArgumentException(field + " must not be null");
		}
		if (value.isBlank()) {
			throw new IllegalArgumentException(field + " must not be blank");
		}
		return value.strip();
	}
}
