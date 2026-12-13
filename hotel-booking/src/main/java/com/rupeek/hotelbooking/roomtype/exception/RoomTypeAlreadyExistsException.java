package com.rupeek.hotelbooking.roomtype.exception;

import java.util.UUID;

public class RoomTypeAlreadyExistsException extends RuntimeException {

	public RoomTypeAlreadyExistsException(UUID propertyId, String name) {
		super("Room type already exists with name: " + name + " for property: " + propertyId);
	}
}
