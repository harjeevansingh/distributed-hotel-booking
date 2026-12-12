package com.rupeek.hotelbooking.property.exception;

import java.util.UUID;

/**
 * Thrown when a property is created for an owner that does not exist.
 */
public class OwnerNotFoundException extends RuntimeException {

	public OwnerNotFoundException(UUID ownerId) {
		super("Owner not found with id: " + ownerId);
	}
}
