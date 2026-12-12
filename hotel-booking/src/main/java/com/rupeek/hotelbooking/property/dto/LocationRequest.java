package com.rupeek.hotelbooking.property.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Address payload for creating a property. Kept separate from the domain
 * {@link com.rupeek.hotelbooking.domain.common.Location} so the API layer does
 * not expose the domain value object directly.
 */
public record LocationRequest(
		@NotBlank String addressLine,
		@NotBlank String city,
		@NotBlank String state,
		@NotBlank String country,
		@NotBlank String postalCode) {
}
