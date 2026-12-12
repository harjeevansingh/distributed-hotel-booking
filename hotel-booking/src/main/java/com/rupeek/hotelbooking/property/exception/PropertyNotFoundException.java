package com.rupeek.hotelbooking.property.exception;

import java.util.UUID;

/**
 * Thrown when a property referenced by an operation does not exist.
 */
public class PropertyNotFoundException extends RuntimeException {

	public PropertyNotFoundException(UUID propertyId) {
		super("Property not found with id: " + propertyId);
	}
}
