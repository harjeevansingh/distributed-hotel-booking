package com.rupeek.hotelbooking.domain.common;

public record Location(
		String addressLine,
		String city,
		String state,
		String country,
		String postalCode) {

	/** Strips whitespace so addresses differing only by padding compare equal. */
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
