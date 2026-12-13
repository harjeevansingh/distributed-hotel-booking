package com.rupeek.hotelbooking.booking;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookingRepository extends JpaRepository<Booking, UUID> {

	/**
	 * Bookings that still hold inventory for the room type over the requested range.
	 * Only {@code PENDING_PAYMENT} and {@code CONFIRMED} consume inventory, and the
	 * overlap uses exclusive check-out — a stay ending the day another begins does
	 * not conflict.
	 */
	@Query("""
			select b from Booking b
			where b.roomTypeId = :roomTypeId
			  and b.status in (com.rupeek.hotelbooking.domain.common.BookingStatus.PENDING_PAYMENT,
			                   com.rupeek.hotelbooking.domain.common.BookingStatus.CONFIRMED)
			  and b.checkInDate < :checkOut
			  and b.checkOutDate > :checkIn
			""")
	List<Booking> findOverlappingInventoryBookings(@Param("roomTypeId") UUID roomTypeId,
			@Param("checkIn") LocalDate checkIn, @Param("checkOut") LocalDate checkOut);

	/** Batch variant for discovery: one query covers many room types instead of one per room type. */
	@Query("""
			select b from Booking b
			where b.roomTypeId in :roomTypeIds
			  and b.status in (com.rupeek.hotelbooking.domain.common.BookingStatus.PENDING_PAYMENT,
			                   com.rupeek.hotelbooking.domain.common.BookingStatus.CONFIRMED)
			  and b.checkInDate < :checkOut
			  and b.checkOutDate > :checkIn
			""")
	List<Booking> findOverlappingInventoryBookingsForRoomTypes(@Param("roomTypeIds") Collection<UUID> roomTypeIds,
			@Param("checkIn") LocalDate checkIn, @Param("checkOut") LocalDate checkOut);
}
