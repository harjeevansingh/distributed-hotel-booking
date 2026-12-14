package com.rupeek.hotelbooking.roomtype.dto;

import java.util.Set;
import java.util.UUID;

import com.rupeek.hotelbooking.domain.common.Amenity;
import com.rupeek.hotelbooking.domain.common.Money;
import com.rupeek.hotelbooking.roomtype.RoomType;
import com.rupeek.hotelbooking.roomtype.RoomTypeStatus;

public record RoomTypeResponse(
		UUID id,
		UUID propertyId,
		String name,
		String description,
		int totalRooms,
		int maxOccupancy,
		Money pricePerNight,
		Set<Amenity> amenities,
		RoomTypeStatus status) {

	public static RoomTypeResponse from(RoomType roomType) {
		return new RoomTypeResponse(roomType.getId(), roomType.getPropertyId(), roomType.getName(),
				roomType.getDescription(), roomType.getTotalRooms(), roomType.getMaxOccupancy(),
				roomType.getPricePerNight(), roomType.getAmenities(), roomType.getStatus());
	}
}
