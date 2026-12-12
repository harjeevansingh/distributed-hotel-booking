package com.rupeek.hotelbooking.property.dto;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

import com.rupeek.hotelbooking.domain.common.Amenity;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request payload for creating a property.
 */
public record CreatePropertyRequest(
		@NotNull UUID ownerId,
		@NotBlank @Size(max = 150) String name,
		@Size(max = 2000) String description,
		@NotNull @Valid LocationRequest location,
		Set<Amenity> amenities) {

	/**
	 * Compact canonical constructor: normalizes a null/absent amenities set to an
	 * empty set and stores an unmodifiable defensive copy.
	 */
	public CreatePropertyRequest {
		amenities = (amenities == null || amenities.isEmpty())
				? Collections.emptySet()
				: Collections.unmodifiableSet(EnumSet.copyOf(amenities));
	}
}
