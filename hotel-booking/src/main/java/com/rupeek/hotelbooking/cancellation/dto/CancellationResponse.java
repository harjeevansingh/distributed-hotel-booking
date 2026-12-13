package com.rupeek.hotelbooking.cancellation.dto;

import java.util.UUID;

import com.rupeek.hotelbooking.domain.common.BookingStatus;
import com.rupeek.hotelbooking.domain.common.Money;

public record CancellationResponse(
		UUID bookingId,
		BookingStatus status,
		Money refundAmount,
		String refundReference) {
}
