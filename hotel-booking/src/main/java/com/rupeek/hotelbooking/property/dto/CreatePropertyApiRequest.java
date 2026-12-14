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
 * API-facing creation payload. The owner is addressed by the request path, so it is
 * deliberately absent here — a client never has to send it twice.
 */
public record CreatePropertyApiRequest(
		@NotBlank @Size(max = 150) String name,
		@Size(max = 2000) String description,
		@NotNull @Valid LocationRequest location,
		Set<Amenity> amenities) {

	/** Null/empty becomes an immutable empty set; otherwise a defensive copy. */
	public CreatePropertyApiRequest {
		amenities = (amenities == null || amenities.isEmpty())
				? Collections.emptySet()
				: Collections.unmodifiableSet(EnumSet.copyOf(amenities));
	}
}
