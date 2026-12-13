package com.rupeek.hotelbooking.booking.dto;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CreateBookingRequest(
		@NotNull UUID roomTypeId,
		@NotNull LocalDate checkInDate,
		@NotNull LocalDate checkOutDate,
		@NotNull @Positive Integer numberOfRooms,
		@NotNull @Positive Integer numberOfGuests) {
}
