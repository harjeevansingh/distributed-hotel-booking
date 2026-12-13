package com.rupeek.hotelbooking.property;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.rupeek.hotelbooking.domain.common.Location;
import com.rupeek.hotelbooking.owner.OwnerRepository;
import com.rupeek.hotelbooking.property.dto.CreatePropertyRequest;
import com.rupeek.hotelbooking.property.dto.LocationRequest;
import com.rupeek.hotelbooking.property.dto.UpdatePropertyRequest;
import com.rupeek.hotelbooking.property.exception.OwnerNotFoundException;
import com.rupeek.hotelbooking.property.exception.PropertyNotFoundException;

@Service
public class PropertyService {

	private final PropertyRepository propertyRepository;
	private final OwnerRepository ownerRepository;

	public PropertyService(PropertyRepository propertyRepository, OwnerRepository ownerRepository) {
		this.propertyRepository = propertyRepository;
		this.ownerRepository = ownerRepository;
	}

	@Transactional
	public Property createProperty(CreatePropertyRequest request) {
		if (!ownerRepository.existsById(request.ownerId())) {
			throw new OwnerNotFoundException(request.ownerId());
		}
		Property property = new Property(
				request.ownerId(),
				request.name(),
				request.description(),
				toLocation(request.location()),
				request.amenities());
		return propertyRepository.save(property);
	}

	/** The owner and status are not editable through this operation. */
	@Transactional
	public Property updateProperty(UUID propertyId, UpdatePropertyRequest request) {
		Property property = findProperty(propertyId);
		property.update(request.name(), request.description(), toLocation(request.location()), request.amenities());
		return propertyRepository.save(property);
	}

	@Transactional
	public Property activateProperty(UUID propertyId) {
		Property property = findProperty(propertyId);
		property.activate();
		return propertyRepository.save(property);
	}

	@Transactional
	public Property deactivateProperty(UUID propertyId) {
		Property property = findProperty(propertyId);
		property.deactivate();
		return propertyRepository.save(property);
	}

	private Property findProperty(UUID propertyId) {
		return propertyRepository.findById(propertyId)
				.orElseThrow(() -> new PropertyNotFoundException(propertyId));
	}

	private static Location toLocation(LocationRequest location) {
		return new Location(
				location.addressLine(),
				location.city(),
				location.state(),
				location.country(),
				location.postalCode());
	}
}
