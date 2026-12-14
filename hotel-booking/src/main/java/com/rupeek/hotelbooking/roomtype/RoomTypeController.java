package com.rupeek.hotelbooking.roomtype;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.rupeek.hotelbooking.roomtype.dto.CreateRoomTypeApiRequest;
import com.rupeek.hotelbooking.roomtype.dto.CreateRoomTypeRequest;
import com.rupeek.hotelbooking.roomtype.dto.RoomTypeResponse;
import com.rupeek.hotelbooking.roomtype.dto.UpdateRoomTypeRequest;

import jakarta.validation.Valid;

@RestController
public class RoomTypeController {

	private final RoomTypeService roomTypeService;

	public RoomTypeController(RoomTypeService roomTypeService) {
		this.roomTypeService = roomTypeService;
	}

	/** The property comes from the path, so a body propertyId can never onboard for another property. */
	@PostMapping("/properties/{propertyId}/room-types")
	@ResponseStatus(HttpStatus.CREATED)
	public RoomTypeResponse create(@PathVariable UUID propertyId,
			@Valid @RequestBody CreateRoomTypeApiRequest request) {
		CreateRoomTypeRequest serviceRequest = new CreateRoomTypeRequest(propertyId, request.name(),
				request.description(), request.totalRooms(), request.maxOccupancy(), request.pricePerNight(),
				request.amenities());
		return RoomTypeResponse.from(roomTypeService.createRoomType(serviceRequest));
	}

	@PutMapping("/room-types/{roomTypeId}")
	public RoomTypeResponse update(@PathVariable UUID roomTypeId, @Valid @RequestBody UpdateRoomTypeRequest request) {
		return RoomTypeResponse.from(roomTypeService.updateRoomType(roomTypeId, request));
	}

	@PatchMapping("/room-types/{roomTypeId}/activate")
	public RoomTypeResponse activate(@PathVariable UUID roomTypeId) {
		return RoomTypeResponse.from(roomTypeService.activateRoomType(roomTypeId));
	}

	@PatchMapping("/room-types/{roomTypeId}/deactivate")
	public RoomTypeResponse deactivate(@PathVariable UUID roomTypeId) {
		return RoomTypeResponse.from(roomTypeService.deactivateRoomType(roomTypeId));
	}
}
