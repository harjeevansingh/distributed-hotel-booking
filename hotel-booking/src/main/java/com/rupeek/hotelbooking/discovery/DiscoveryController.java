package com.rupeek.hotelbooking.discovery;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.rupeek.hotelbooking.discovery.dto.PropertyDiscoveryPage;

@RestController
public class DiscoveryController {

	private final PropertyDiscoveryService propertyDiscoveryService;

	public DiscoveryController(PropertyDiscoveryService propertyDiscoveryService) {
		this.propertyDiscoveryService = propertyDiscoveryService;
	}

	/**
	 * Browsing without dates needs no inventory check; supplying both dates turns it
	 * into an availability search. The date pairing, date order and guest-count rules
	 * live in the service, which is the single place discovery is defined.
	 */
	@GetMapping("/properties")
	public PropertyDiscoveryPage discover(
			@RequestParam(required = false) String city,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate checkIn,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate checkOut,
			@RequestParam(required = false) Integer numberOfGuests,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size) {
		requireNonNegativePage(page);
		requirePositiveSize(size);
		return propertyDiscoveryService.discover(city, page, size, checkIn, checkOut, numberOfGuests);
	}

	/** The service coerces an invalid page, so the API rejects it instead of guessing. */
	private static void requireNonNegativePage(int page) {
		if (page < 0) {
			throw new IllegalArgumentException("page must not be negative: " + page);
		}
	}

	/** The service falls back to its default size, so the API rejects an invalid one. */
	private static void requirePositiveSize(int size) {
		if (size <= 0) {
			throw new IllegalArgumentException("size must be greater than zero: " + size);
		}
	}
}
