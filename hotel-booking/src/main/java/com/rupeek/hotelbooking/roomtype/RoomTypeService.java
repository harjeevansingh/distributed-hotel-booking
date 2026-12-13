package com.rupeek.hotelbooking.roomtype;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.rupeek.hotelbooking.domain.common.Money;
import com.rupeek.hotelbooking.property.PropertyRepository;
import com.rupeek.hotelbooking.property.exception.PropertyNotFoundException;
import com.rupeek.hotelbooking.roomtype.dto.CreateRoomTypeRequest;
import com.rupeek.hotelbooking.roomtype.dto.UpdateRoomTypeRequest;
import com.rupeek.hotelbooking.roomtype.exception.RoomTypeAlreadyExistsException;
import com.rupeek.hotelbooking.roomtype.exception.RoomTypeNotFoundException;

@Service
public class RoomTypeService {

	private final RoomTypeRepository roomTypeRepository;
	private final PropertyRepository propertyRepository;

	public RoomTypeService(RoomTypeRepository roomTypeRepository, PropertyRepository propertyRepository) {
		this.roomTypeRepository = roomTypeRepository;
		this.propertyRepository = propertyRepository;
	}

	@Transactional
	public RoomType createRoomType(CreateRoomTypeRequest request) {
		if (!propertyRepository.existsById(request.propertyId())) {
			throw new PropertyNotFoundException(request.propertyId());
		}
		String normalizedName = request.name().strip();
		if (roomTypeRepository.existsByPropertyIdAndNameIgnoreCase(request.propertyId(), normalizedName)) {
			throw new RoomTypeAlreadyExistsException(request.propertyId(), normalizedName);
		}
		RoomType roomType = new RoomType(
				request.propertyId(),
				normalizedName,
				request.description(),
				request.totalRooms(),
				request.maxOccupancy(),
				Money.of(request.pricePerNight()),
				request.amenities());
		return roomTypeRepository.save(roomType);
	}

	/** The referenced property is not re-checked. */
	@Transactional
	public RoomType updateRoomType(UUID roomTypeId, UpdateRoomTypeRequest request) {
		RoomType roomType = roomTypeRepository.findById(roomTypeId)
				.orElseThrow(() -> new RoomTypeNotFoundException(roomTypeId));
		String normalizedName = request.name().strip();
		if (roomTypeRepository.existsByPropertyIdAndNameIgnoreCaseAndIdNot(
				roomType.getPropertyId(), normalizedName, roomTypeId)) {
			throw new RoomTypeAlreadyExistsException(roomType.getPropertyId(), normalizedName);
		}
		roomType.update(
				normalizedName,
				request.description(),
				request.totalRooms(),
				request.maxOccupancy(),
				Money.of(request.pricePerNight()),
				request.amenities());
		return roomTypeRepository.save(roomType);
	}

	@Transactional
	public RoomType activateRoomType(UUID roomTypeId) {
		RoomType roomType = roomTypeRepository.findById(roomTypeId)
				.orElseThrow(() -> new RoomTypeNotFoundException(roomTypeId));
		roomType.activate();
		return roomTypeRepository.save(roomType);
	}

	@Transactional
	public RoomType deactivateRoomType(UUID roomTypeId) {
		RoomType roomType = roomTypeRepository.findById(roomTypeId)
				.orElseThrow(() -> new RoomTypeNotFoundException(roomTypeId));
		roomType.deactivate();
		return roomTypeRepository.save(roomType);
	}
}
