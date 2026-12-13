package com.rupeek.hotelbooking.property.dto;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

import com.rupeek.hotelbooking.domain.common.Amenity;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * The owning owner and the status are not editable, so they are deliberately
 * absent from this request.
 */
public record UpdatePropertyRequest(
		@NotBlank @Size(max = 150) String name,
		@Size(max = 2000) String description,
		@NotNull @Valid LocationRequest location,
		Set<Amenity> amenities) {

	/** Null/empty becomes an immutable empty set; otherwise a defensive copy. */
	public UpdatePropertyRequest {
		amenities = (amenities == null || amenities.isEmpty())
				? Collections.emptySet()
				: Collections.unmodifiableSet(EnumSet.copyOf(amenities));
	}
}
