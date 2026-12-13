package com.rupeek.hotelbooking.discovery;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.rupeek.hotelbooking.availability.AvailabilityService;
import com.rupeek.hotelbooking.booking.Booking;
import com.rupeek.hotelbooking.booking.BookingRepository;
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

	private static final Comparator<PropertyDiscoveryView> NAME_THEN_ID = Comparator
			.comparing(PropertyDiscoveryView::name)
			.thenComparing(view -> view.id().toString());

	private final PropertyRepository propertyRepository;
	private final RoomTypeRepository roomTypeRepository;
	private final BookingRepository bookingRepository;
	private final AvailabilityService availabilityService;

	public PropertyDiscoveryService(PropertyRepository propertyRepository, RoomTypeRepository roomTypeRepository,
			BookingRepository bookingRepository, AvailabilityService availabilityService) {
		this.propertyRepository = propertyRepository;
		this.roomTypeRepository = roomTypeRepository;
		this.bookingRepository = bookingRepository;
		this.availabilityService = availabilityService;
	}

	/** Date-less browsing. */
	@Transactional(readOnly = true)
	public PropertyDiscoveryPage discover(String city, Integer page, Integer size) {
		return discover(city, page, size, null, null);
	}

	@Transactional(readOnly = true)
	public PropertyDiscoveryPage discover(String city, Integer page, Integer size, LocalDate checkIn,
			LocalDate checkOut) {
		if ((checkIn == null) != (checkOut == null)) {
			throw new IllegalArgumentException("check-in and check-out dates must be supplied together");
		}
		if (checkIn != null && !checkIn.isBefore(checkOut)) {
			throw new IllegalArgumentException("check-in date must be before check-out date");
		}

		int safePage = normalizePage(page);
		int safeSize = normalizeSize(size);
		String cityFilter = (city == null || city.isBlank()) ? null : city.strip();

		if (checkIn == null) {
			return discoverEligible(cityFilter, safePage, safeSize);
		}
		return discoverAvailable(cityFilter, safePage, safeSize, checkIn, checkOut);
	}

	/**
	 * Eligibility (an active property with an active room type) is decided entirely
	 * in the database, so paging stays in the database too.
	 */
	private PropertyDiscoveryPage discoverEligible(String cityFilter, int page, int size) {
		Pageable pageable = PageRequest.of(page, size, Sort.by("name", "id").ascending());
		Page<Property> propertyPage = propertyRepository.findForDiscovery(cityFilter, pageable);
		loadPropertyAmenities(propertyPage.getContent());
		Map<UUID, List<RoomType>> roomTypesByProperty = loadRoomTypes(propertyPage.getContent());

		List<PropertyDiscoveryView> content = propertyPage.getContent().stream()
				.map(property -> toView(property, roomTypesByProperty.getOrDefault(property.getId(), List.of())))
				.toList();

		return new PropertyDiscoveryPage(content, page, size, propertyPage.getTotalElements(),
				propertyPage.getTotalPages());
	}

	/**
	 * Availability depends on per-night occupancy, which SQL cannot express without a
	 * night-by-night join, so the candidates are filtered in memory and only then
	 * paged — the page contents, totalElements and totalPages all describe the
	 * filtered set.
	 */
	private PropertyDiscoveryPage discoverAvailable(String cityFilter, int page, int size, LocalDate checkIn,
			LocalDate checkOut) {
		List<Property> candidates = propertyRepository.findForDiscovery(cityFilter, Pageable.unpaged()).getContent();
		if (candidates.isEmpty()) {
			return new PropertyDiscoveryPage(List.of(), page, size, 0, 0);
		}

		loadPropertyAmenities(candidates);
		Map<UUID, List<RoomType>> roomTypesByProperty = loadRoomTypes(candidates);
		Map<UUID, List<Booking>> bookingsByRoomType = loadOverlappingBookings(roomTypesByProperty, checkIn, checkOut);

		List<PropertyDiscoveryView> available = candidates.stream()
				.map(property -> toAvailableView(property, roomTypesByProperty, bookingsByRoomType, checkIn, checkOut))
				.flatMap(Optional::stream)
				.sorted(NAME_THEN_ID)
				.toList();

		int from = (int) Math.min((long) page * size, available.size());
		int to = Math.min(from + size, available.size());
		int totalPages = available.isEmpty() ? 0 : (int) Math.ceil((double) available.size() / size);

		return new PropertyDiscoveryPage(List.copyOf(available.subList(from, to)), page, size, available.size(),
				totalPages);
	}

	/**
	 * Initializes the lazy amenity collections of the properties in one query, so
	 * mapping does not fall back to one select per property.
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

	private Map<UUID, List<Booking>> loadOverlappingBookings(Map<UUID, List<RoomType>> roomTypesByProperty,
			LocalDate checkIn, LocalDate checkOut) {
		List<UUID> roomTypeIds = roomTypesByProperty.values().stream()
				.flatMap(List::stream)
				.map(RoomType::getId)
				.toList();
		if (roomTypeIds.isEmpty()) {
			return Map.of();
		}
		return bookingRepository
				.findOverlappingInventoryBookingsForRoomTypes(roomTypeIds, checkIn, checkOut)
				.stream()
				.collect(Collectors.groupingBy(Booking::getRoomTypeId));
	}

	private static PropertyDiscoveryView toView(Property property, List<RoomType> roomTypes) {
		return new PropertyDiscoveryView(property.getId(), property.getName(), property.getDescription(),
				property.getLocation(), property.getAmenities(),
				roomTypes.stream().map(PropertyDiscoveryService::toRoomTypeView).toList());
	}

	/** Empty when the property has no room type with a free room, so it drops out of the page. */
	private Optional<PropertyDiscoveryView> toAvailableView(Property property, Map<UUID, List<RoomType>> roomTypesByProperty,
			Map<UUID, List<Booking>> bookingsByRoomType, LocalDate checkIn, LocalDate checkOut) {
		List<RoomTypeView> availableRoomTypes = roomTypesByProperty.getOrDefault(property.getId(), List.of()).stream()
				.filter(roomType -> availabilityService.availableRoomsFor(roomType, property.getStatus(),
						bookingsByRoomType.getOrDefault(roomType.getId(), List.of()), checkIn, checkOut) > 0)
				.map(PropertyDiscoveryService::toRoomTypeView)
				.toList();
		if (availableRoomTypes.isEmpty()) {
			return Optional.empty();
		}
		return Optional.of(new PropertyDiscoveryView(property.getId(), property.getName(), property.getDescription(),
				property.getLocation(), property.getAmenities(), availableRoomTypes));
	}

	private static RoomTypeView toRoomTypeView(RoomType roomType) {
		return new RoomTypeView(roomType.getId(), roomType.getName(), roomType.getDescription(),
				roomType.getMaxOccupancy(), roomType.getPricePerNight(), roomType.getAmenities());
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
