package com.rupeek.hotelbooking.availability;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.rupeek.hotelbooking.booking.Booking;
import com.rupeek.hotelbooking.booking.BookingRepository;
import com.rupeek.hotelbooking.property.Property;
import com.rupeek.hotelbooking.property.PropertyRepository;
import com.rupeek.hotelbooking.property.PropertyStatus;
import com.rupeek.hotelbooking.property.exception.PropertyNotFoundException;
import com.rupeek.hotelbooking.roomtype.RoomType;
import com.rupeek.hotelbooking.roomtype.RoomTypeRepository;
import com.rupeek.hotelbooking.roomtype.RoomTypeStatus;
import com.rupeek.hotelbooking.roomtype.exception.RoomTypeNotFoundException;

@Service
public class AvailabilityService {

	private final RoomTypeRepository roomTypeRepository;
	private final PropertyRepository propertyRepository;
	private final BookingRepository bookingRepository;

	public AvailabilityService(RoomTypeRepository roomTypeRepository, PropertyRepository propertyRepository,
			BookingRepository bookingRepository) {
		this.roomTypeRepository = roomTypeRepository;
		this.propertyRepository = propertyRepository;
		this.bookingRepository = bookingRepository;
	}

	/**
	 * Rooms of the room type that can still be sold for the requested stay. An
	 * inactive room type or property is not sellable at all.
	 */
	@Transactional(readOnly = true)
	public int getAvailableRooms(UUID roomTypeId, LocalDate checkIn, LocalDate checkOut) {
		if (roomTypeId == null) {
			throw new IllegalArgumentException("roomTypeId must not be null");
		}
		if (checkIn == null || checkOut == null) {
			throw new IllegalArgumentException("check-in and check-out dates must not be null");
		}
		if (!checkIn.isBefore(checkOut)) {
			throw new IllegalArgumentException("check-in date must be before check-out date");
		}

		RoomType roomType = roomTypeRepository.findById(roomTypeId)
				.orElseThrow(() -> new RoomTypeNotFoundException(roomTypeId));
		if (roomType.getStatus() != RoomTypeStatus.ACTIVE) {
			return 0;
		}

		Property property = propertyRepository.findById(roomType.getPropertyId())
				.orElseThrow(() -> new PropertyNotFoundException(roomType.getPropertyId()));
		if (property.getStatus() != PropertyStatus.ACTIVE) {
			return 0;
		}

		return availableRoomsFor(roomType, property.getStatus(),
				bookingRepository.findOverlappingInventoryBookings(roomTypeId, checkIn, checkOut), checkIn, checkOut);
	}

	/**
	 * Availability for an already-loaded room type, so batch callers (discovery) do
	 * not re-fetch the room type, property or bookings per room type. Uses the same
	 * per-night occupancy calculation.
	 */
	public int availableRoomsFor(RoomType roomType, PropertyStatus propertyStatus, List<Booking> overlappingBookings,
			LocalDate checkIn, LocalDate checkOut) {
		if (roomType.getStatus() != RoomTypeStatus.ACTIVE || propertyStatus != PropertyStatus.ACTIVE) {
			return 0;
		}
		return Math.max(0, roomType.getTotalRooms() - maximumNightlyOccupancy(overlappingBookings, checkIn, checkOut));
	}

	/**
	 * A booking holds its rooms on every night it spans, so the peak nightly
	 * occupancy — not the sum across the stay — is what limits availability.
	 */
	private static int maximumNightlyOccupancy(List<Booking> bookings, LocalDate checkIn, LocalDate checkOut) {
		int maximum = 0;
		for (LocalDate night = checkIn; night.isBefore(checkOut); night = night.plusDays(1)) {
			int occupied = 0;
			for (Booking booking : bookings) {
				// Exclusive check-out: the booking covers the night when it starts
				// before the night ends and ends after the night starts.
				boolean coversNight = booking.getCheckInDate().isBefore(night.plusDays(1))
						&& booking.getCheckOutDate().isAfter(night);
				if (coversNight) {
					occupied += booking.getNumberOfRooms();
				}
			}
			maximum = Math.max(maximum, occupied);
		}
		return maximum;
	}
}
