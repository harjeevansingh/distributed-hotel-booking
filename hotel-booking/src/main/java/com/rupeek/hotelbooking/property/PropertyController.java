package com.rupeek.hotelbooking.property;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.rupeek.hotelbooking.property.dto.CreatePropertyApiRequest;
import com.rupeek.hotelbooking.property.dto.CreatePropertyRequest;
import com.rupeek.hotelbooking.property.dto.PropertyResponse;
import com.rupeek.hotelbooking.property.dto.UpdatePropertyRequest;

import jakarta.validation.Valid;

@RestController
public class PropertyController {

	private final PropertyService propertyService;

	public PropertyController(PropertyService propertyService) {
		this.propertyService = propertyService;
	}

	/** The owner comes from the path, so a body ownerId can never onboard for someone else. */
	@PostMapping("/owners/{ownerId}/properties")
	@ResponseStatus(HttpStatus.CREATED)
	public PropertyResponse create(@PathVariable UUID ownerId, @Valid @RequestBody CreatePropertyApiRequest request) {
		CreatePropertyRequest serviceRequest = new CreatePropertyRequest(ownerId, request.name(),
				request.description(), request.location(), request.amenities());
		return PropertyResponse.from(propertyService.createProperty(serviceRequest));
	}

	@PutMapping("/properties/{propertyId}")
	public PropertyResponse update(@PathVariable UUID propertyId, @Valid @RequestBody UpdatePropertyRequest request) {
		return PropertyResponse.from(propertyService.updateProperty(propertyId, request));
	}

	@PatchMapping("/properties/{propertyId}/activate")
	public PropertyResponse activate(@PathVariable UUID propertyId) {
		return PropertyResponse.from(propertyService.activateProperty(propertyId));
	}

	@PatchMapping("/properties/{propertyId}/deactivate")
	public PropertyResponse deactivate(@PathVariable UUID propertyId) {
		return PropertyResponse.from(propertyService.deactivateProperty(propertyId));
	}
}
