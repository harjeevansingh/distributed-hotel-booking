package com.rupeek.hotelbooking.discovery.dto;

import java.util.Set;
import java.util.UUID;

import com.rupeek.hotelbooking.domain.common.Amenity;
import com.rupeek.hotelbooking.domain.common.Money;

/** Discovery view of a room type; deliberately omits {@code totalRooms}, which is not inventory. */
public record RoomTypeView(
		UUID id,
		String name,
		String description,
		int maxOccupancy,
		Money pricePerNight,
		Set<Amenity> amenities) {
}
