package com.rupeek.hotelbooking.roomtype;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoomTypeRepository extends JpaRepository<RoomType, UUID> {

	boolean existsByPropertyIdAndNameIgnoreCase(UUID propertyId, String name);

	boolean existsByPropertyIdAndNameIgnoreCaseAndIdNot(UUID propertyId, String name, UUID id);

	/** Loads amenities with the room types so mapping a discovery page fires no extra queries. */
	@EntityGraph(attributePaths = "amenities")
	List<RoomType> findByPropertyIdInAndStatus(Collection<UUID> propertyIds, RoomTypeStatus status);
}
