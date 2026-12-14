package com.rupeek.hotelbooking.roomtype.dto;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

import com.rupeek.hotelbooking.domain.common.Amenity;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * API-facing creation payload. The property is addressed by the request path, so it is
 * deliberately absent here — a client never has to send it twice.
 */
public record CreateRoomTypeApiRequest(
		@NotBlank @Size(max = 150) String name,
		@Size(max = 2000) String description,
		@NotNull @Positive Integer totalRooms,
		@NotNull @Positive Integer maxOccupancy,
		@NotNull @DecimalMin("0.01") BigDecimal pricePerNight,
		Set<Amenity> amenities) {

	/** Null/empty becomes an immutable empty set; otherwise a defensive copy. */
	public CreateRoomTypeApiRequest {
		amenities = (amenities == null || amenities.isEmpty())
				? Collections.emptySet()
				: Collections.unmodifiableSet(EnumSet.copyOf(amenities));
	}
}
