package com.rupeek.hotelbooking.common.web;

import java.util.stream.Collectors;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.rupeek.hotelbooking.booking.exception.BookingNotFoundException;
import com.rupeek.hotelbooking.owner.exception.OwnerAlreadyExistsException;
import com.rupeek.hotelbooking.property.exception.OwnerNotFoundException;
import com.rupeek.hotelbooking.property.exception.PropertyNotFoundException;
import com.rupeek.hotelbooking.roomtype.exception.RoomTypeAlreadyExistsException;
import com.rupeek.hotelbooking.roomtype.exception.RoomTypeNotFoundException;

/**
 * Translates the exceptions the API can legitimately raise into status codes.
 * Only the message is exposed — never a stack trace or internal detail.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

	@ExceptionHandler({ RoomTypeNotFoundException.class, PropertyNotFoundException.class,
			BookingNotFoundException.class, OwnerNotFoundException.class })
	@ResponseStatus(HttpStatus.NOT_FOUND)
	public ApiError notFound(RuntimeException exception) {
		return new ApiError(exception.getMessage(), HttpStatus.NOT_FOUND.value());
	}

	/** Request-body violations and invalid values (e.g. dates, guest capacity). */
	@ExceptionHandler({ IllegalArgumentException.class, MethodArgumentNotValidException.class })
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	public ApiError badRequest(Exception exception) {
		return new ApiError(messageOf(exception), HttpStatus.BAD_REQUEST.value());
	}

	/** Business conflicts: insufficient inventory, an inactive room type/property, a duplicate payment, … */
	@ExceptionHandler({ IllegalStateException.class, DataIntegrityViolationException.class,
			RoomTypeAlreadyExistsException.class, OwnerAlreadyExistsException.class })
	@ResponseStatus(HttpStatus.CONFLICT)
	public ApiError conflict(Exception exception) {
		return new ApiError(messageOf(exception), HttpStatus.CONFLICT.value());
	}

	private static String messageOf(Exception exception) {
		if (exception instanceof MethodArgumentNotValidException validationException) {
			String message = validationException.getBindingResult().getFieldErrors().stream()
					.map(error -> error.getField() + " " + error.getDefaultMessage())
					.collect(Collectors.joining(", "));
			return message.isEmpty() ? "Invalid request" : message;
		}
		return exception.getMessage();
	}
}
