package com.rupeek.hotelbooking.booking.dto;

import java.time.LocalDate;
import java.util.UUID;

import com.rupeek.hotelbooking.booking.Booking;
import com.rupeek.hotelbooking.domain.common.BookingStatus;
import com.rupeek.hotelbooking.domain.common.Money;

public record BookingResponse(
		UUID id,
		UUID roomTypeId,
		LocalDate checkInDate,
		LocalDate checkOutDate,
		int numberOfRooms,
		int numberOfGuests,
		Money pricePerNight,
		Money totalAmount,
		BookingStatus status) {

	public static BookingResponse from(Booking booking) {
		return new BookingResponse(booking.getId(), booking.getRoomTypeId(), booking.getCheckInDate(),
				booking.getCheckOutDate(), booking.getNumberOfRooms(), booking.getNumberOfGuests(),
				booking.getPricePerNight(), booking.getTotalAmount(), booking.getStatus());
	}
}
