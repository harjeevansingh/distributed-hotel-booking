package com.rupeek.hotelbooking.discovery;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.rupeek.hotelbooking.discovery.dto.PropertyDiscoveryPage;
import com.rupeek.hotelbooking.discovery.dto.PropertyDiscoveryView;
import com.rupeek.hotelbooking.discovery.dto.RoomTypeView;
import com.rupeek.hotelbooking.property.Property;
import com.rupeek.hotelbooking.property.PropertyRepository;
import com.rupeek.hotelbooking.roomtype.RoomType;
import com.rupeek.hotelbooking.roomtype.RoomTypeRepository;
import com.rupeek.hotelbooking.roomtype.RoomTypeStatus;

@Service
public class PropertyDiscoveryService {

	private static final int DEFAULT_PAGE_SIZE = 20;
	private static final int MAX_PAGE_SIZE = 100;

	private final PropertyRepository propertyRepository;
	private final RoomTypeRepository roomTypeRepository;

	public PropertyDiscoveryService(PropertyRepository propertyRepository, RoomTypeRepository roomTypeRepository) {
		this.propertyRepository = propertyRepository;
		this.roomTypeRepository = roomTypeRepository;
	}

	/**
	 * Reads eligible properties, their amenities and their active room types with a
	 * constant number of queries — each collection is loaded once for the whole page
	 * and grouped in memory, so query count does not grow with the page size.
	 */
	@Transactional(readOnly = true)
	public PropertyDiscoveryPage discover(String city, Integer page, Integer size) {
		Pageable pageable = PageRequest.of(normalizePage(page), normalizeSize(size),
				Sort.by("name", "id").ascending());
		String cityFilter = (city == null || city.isBlank()) ? null : city.strip();

		Page<Property> propertyPage = propertyRepository.findForDiscovery(cityFilter, pageable);
		loadPropertyAmenities(propertyPage.getContent());
		Map<UUID, List<RoomType>> roomTypesByProperty = loadRoomTypes(propertyPage.getContent());

		List<PropertyDiscoveryView> content = propertyPage.getContent().stream()
				.map(property -> toView(property, roomTypesByProperty.getOrDefault(property.getId(), List.of())))
				.toList();

		return new PropertyDiscoveryPage(content, pageable.getPageNumber(), pageable.getPageSize(),
				propertyPage.getTotalElements(), propertyPage.getTotalPages());
	}

	/**
	 * Initializes the lazy amenity collections of the paged properties in one query,
	 * so mapping does not fall back to one select per property.
	 */
	private void loadPropertyAmenities(List<Property> properties) {
		if (properties.isEmpty()) {
			return;
		}
		propertyRepository.findByIdIn(properties.stream().map(Property::getId).toList());
	}

	private Map<UUID, List<RoomType>> loadRoomTypes(List<Property> properties) {
		if (properties.isEmpty()) {
			return Map.of();
		}
		List<UUID> propertyIds = properties.stream().map(Property::getId).toList();
		return roomTypeRepository.findByPropertyIdInAndStatus(propertyIds, RoomTypeStatus.ACTIVE).stream()
				.collect(Collectors.groupingBy(RoomType::getPropertyId));
	}

	private static PropertyDiscoveryView toView(Property property, List<RoomType> roomTypes) {
		List<RoomTypeView> roomTypeViews = roomTypes.stream()
				.map(roomType -> new RoomTypeView(roomType.getId(), roomType.getName(), roomType.getDescription(),
						roomType.getMaxOccupancy(), roomType.getPricePerNight(), roomType.getAmenities()))
				.toList();
		return new PropertyDiscoveryView(property.getId(), property.getName(), property.getDescription(),
				property.getLocation(), property.getAmenities(), roomTypeViews);
	}

	private static int normalizePage(Integer page) {
		return (page == null || page < 0) ? 0 : page;
	}

	private static int normalizeSize(Integer size) {
		if (size == null || size <= 0) {
			return DEFAULT_PAGE_SIZE;
		}
		return Math.min(size, MAX_PAGE_SIZE);
	}
}
