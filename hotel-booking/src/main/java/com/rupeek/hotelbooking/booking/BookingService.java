package com.rupeek.hotelbooking.booking;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.rupeek.hotelbooking.availability.AvailabilityService;
import com.rupeek.hotelbooking.booking.dto.CreateBookingRequest;
import com.rupeek.hotelbooking.property.Property;
import com.rupeek.hotelbooking.property.PropertyRepository;
import com.rupeek.hotelbooking.property.PropertyStatus;
import com.rupeek.hotelbooking.property.exception.PropertyNotFoundException;
import com.rupeek.hotelbooking.roomtype.RoomType;
import com.rupeek.hotelbooking.roomtype.RoomTypeRepository;
import com.rupeek.hotelbooking.roomtype.RoomTypeStatus;
import com.rupeek.hotelbooking.roomtype.exception.RoomTypeNotFoundException;

@Service
public class BookingService {

	private final RoomTypeRepository roomTypeRepository;
	private final PropertyRepository propertyRepository;
	private final BookingRepository bookingRepository;
	private final AvailabilityService availabilityService;

	public BookingService(RoomTypeRepository roomTypeRepository, PropertyRepository propertyRepository,
			BookingRepository bookingRepository, AvailabilityService availabilityService) {
		this.roomTypeRepository = roomTypeRepository;
		this.propertyRepository = propertyRepository;
		this.bookingRepository = bookingRepository;
		this.availabilityService = availabilityService;
	}

	/**
	 * Books rooms for the requested stay at the room type's current price.
	 *
	 * <p>The room type is locked for the whole transaction before availability is
	 * read, so concurrent attempts for the same room type cannot both pass the check
	 * and oversell it.
	 */
	@Transactional
	public Booking createBooking(CreateBookingRequest request) {
		RoomType roomType = roomTypeRepository.findByIdForUpdate(request.roomTypeId())
				.orElseThrow(() -> new RoomTypeNotFoundException(request.roomTypeId()));
		if (roomType.getStatus() != RoomTypeStatus.ACTIVE) {
			throw new IllegalStateException("Room type is not active: " + request.roomTypeId());
		}

		Property property = propertyRepository.findById(roomType.getPropertyId())
				.orElseThrow(() -> new PropertyNotFoundException(roomType.getPropertyId()));
		if (property.getStatus() != PropertyStatus.ACTIVE) {
			throw new IllegalStateException("Property is not active: " + property.getId());
		}

		Booking.requireValidStay(request.checkInDate(), request.checkOutDate());
		int guestCapacity = roomType.getMaxOccupancy() * request.numberOfRooms();
		if (request.numberOfGuests() > guestCapacity) {
			throw new IllegalArgumentException("numberOfGuests must not exceed the " + guestCapacity
					+ " guest capacity of " + request.numberOfRooms() + " room(s)");
		}

		List<Booking> overlapping = bookingRepository.findOverlappingInventoryBookings(roomType.getId(),
				request.checkInDate(), request.checkOutDate());
		int availableRooms = availabilityService.availableRoomsFor(roomType, property.getStatus(), overlapping,
				request.checkInDate(), request.checkOutDate());
		if (request.numberOfRooms() > availableRooms) {
			throw new IllegalStateException("Only " + availableRooms + " room(s) available but "
					+ request.numberOfRooms() + " requested");
		}

		Booking booking = new Booking(roomType.getId(), request.checkInDate(), request.checkOutDate(),
				request.numberOfRooms(), request.numberOfGuests(), roomType.getPricePerNight());
		return bookingRepository.save(booking);
	}
}
