package com.rupeek.hotelbooking.cancellation;

import java.util.UUID;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import com.rupeek.hotelbooking.cancellation.dto.CancellationResponse;

@RestController
public class CancellationController {

	private final CancellationService cancellationService;

	public CancellationController(CancellationService cancellationService) {
		this.cancellationService = cancellationService;
	}

	@PostMapping("/bookings/{bookingId}/cancel")
	public CancellationResponse cancel(@PathVariable UUID bookingId) {
		return cancellationService.cancelBooking(bookingId);
	}
}
