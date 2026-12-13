package com.rupeek.hotelbooking.roomtype;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface RoomTypeRepository extends JpaRepository<RoomType, UUID> {

	boolean existsByPropertyIdAndNameIgnoreCase(UUID propertyId, String name);

	boolean existsByPropertyIdAndNameIgnoreCaseAndIdNot(UUID propertyId, String name, UUID id);

	/** Loads amenities with the room types so mapping a discovery page fires no extra queries. */
	@EntityGraph(attributePaths = "amenities")
	List<RoomType> findByPropertyIdInAndStatus(Collection<UUID> propertyIds, RoomTypeStatus status);

	/**
	 * Borrows the room type row for the caller's whole transaction. Booking creation
	 * uses this so two concurrent bookings for the same room type cannot both read
	 * the same availability and oversell it.
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select rt from RoomType rt where rt.id = :id")
	Optional<RoomType> findByIdForUpdate(@Param("id") UUID id);
}
