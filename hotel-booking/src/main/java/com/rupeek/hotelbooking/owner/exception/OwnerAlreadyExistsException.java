package com.rupeek.hotelbooking.owner.exception;

/**
 * Thrown when an {@code Owner} with the given email already exists.
 */
public class OwnerAlreadyExistsException extends RuntimeException {

	public OwnerAlreadyExistsException(String message) {
		super(message);
	}
}
