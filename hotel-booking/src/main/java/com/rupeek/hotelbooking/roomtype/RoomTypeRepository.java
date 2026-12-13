package com.rupeek.hotelbooking.roomtype;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RoomTypeRepository extends JpaRepository<RoomType, UUID> {

	boolean existsByPropertyIdAndNameIgnoreCase(UUID propertyId, String name);

	boolean existsByPropertyIdAndNameIgnoreCaseAndIdNot(UUID propertyId, String name, UUID id);
}
