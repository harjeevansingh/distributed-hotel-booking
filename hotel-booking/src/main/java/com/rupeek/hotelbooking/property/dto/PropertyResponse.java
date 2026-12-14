package com.rupeek.hotelbooking.property.dto;

import java.util.Set;
import java.util.UUID;

import com.rupeek.hotelbooking.domain.common.Amenity;
import com.rupeek.hotelbooking.domain.common.Location;
import com.rupeek.hotelbooking.property.Property;
import com.rupeek.hotelbooking.property.PropertyStatus;

public record PropertyResponse(
		UUID id,
		UUID ownerId,
		String name,
		String description,
		Location location,
		Set<Amenity> amenities,
		PropertyStatus status) {

	public static PropertyResponse from(Property property) {
		return new PropertyResponse(property.getId(), property.getOwnerId(), property.getName(),
				property.getDescription(), property.getLocation(), property.getAmenities(), property.getStatus());
	}
}
