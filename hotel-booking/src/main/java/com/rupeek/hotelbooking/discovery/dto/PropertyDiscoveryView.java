package com.rupeek.hotelbooking.discovery.dto;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.rupeek.hotelbooking.domain.common.Amenity;
import com.rupeek.hotelbooking.domain.common.Location;

public record PropertyDiscoveryView(
		UUID id,
		String name,
		String description,
		Location location,
		Set<Amenity> amenities,
		List<RoomTypeView> roomTypes) {
}
