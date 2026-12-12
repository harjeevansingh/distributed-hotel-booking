package com.rupeek.hotelbooking.property.exception;

import java.util.UUID;

public class PropertyNotFoundException extends RuntimeException {

	public PropertyNotFoundException(UUID propertyId) {
		super("Property not found with id: " + propertyId);
	}
}
