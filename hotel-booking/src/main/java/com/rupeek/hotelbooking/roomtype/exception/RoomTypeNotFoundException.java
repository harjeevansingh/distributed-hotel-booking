package com.rupeek.hotelbooking.roomtype.exception;

import java.util.UUID;

public class RoomTypeNotFoundException extends RuntimeException {

	public RoomTypeNotFoundException(UUID roomTypeId) {
		super("Room type not found with id: " + roomTypeId);
	}
}
