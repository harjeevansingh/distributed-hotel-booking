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

	/**
	 * Mirrors the date-less query order (name, then id). Ids are compared as unsigned
	 * bytes because UUID's natural ordering is signed and would disagree with the
	 * database's.
	 */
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
		return discover(city, page, size, null, null, null);
	}

	/** Dated browsing without a party size. */
	@Transactional(readOnly = true)
	public PropertyDiscoveryPage discover(String city, Integer page, Integer size, LocalDate checkIn,
			LocalDate checkOut) {
		return discover(city, page, size, checkIn, checkOut, null);
	}

	/**
	 * @param numberOfGuests optional party size; when given, a room type only qualifies
	 *        if it can host the party — by date-specific inventory for a dated search,
	 *        or by the room type's own capacity when browsing without dates.
	 */
	@Transactional(readOnly = true)
	public PropertyDiscoveryPage discover(String city, Integer page, Integer size, LocalDate checkIn,
			LocalDate checkOut, Integer numberOfGuests) {
		if ((checkIn == null) != (checkOut == null)) {
			throw new IllegalArgumentException("check-in and check-out dates must be supplied together");
		}
		if (checkIn != null && !checkIn.isBefore(checkOut)) {
			throw new IllegalArgumentException("check-in date must be before check-out date");
		}
		if (numberOfGuests != null && numberOfGuests <= 0) {
			throw new IllegalArgumentException("numberOfGuests must be greater than zero");
		}

		int safePage = normalizePage(page);
		int safeSize = normalizeSize(size);
		String cityFilter = (city == null || city.isBlank()) ? null : city.strip();

		if (checkIn == null) {
			return numberOfGuests == null
					? discoverEligible(cityFilter, safePage, safeSize)
					: discoverEligibleForGuests(cityFilter, safePage, safeSize, numberOfGuests);
		}
		return discoverAvailable(cityFilter, safePage, safeSize, checkIn, checkOut, numberOfGuests);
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
	 * Undated search with a party size: nothing is dated, so qualification asks only
	 * whether the room type has enough rooms to sell for the party — no inventory is
	 * claimed and no booking is read. Capacity is a per-room-type attribute, so the
	 * candidates are filtered in memory and paged there.
	 */
	private PropertyDiscoveryPage discoverEligibleForGuests(String cityFilter, int page, int size,
			int numberOfGuests) {
		List<Property> candidates = propertyRepository.findForDiscovery(cityFilter, Pageable.unpaged()).getContent();
		if (candidates.isEmpty()) {
			return new PropertyDiscoveryPage(List.of(), page, size, 0, 0);
		}

		loadPropertyAmenities(candidates);
		Map<UUID, List<RoomType>> roomTypesByProperty = loadRoomTypes(candidates);

		List<PropertyDiscoveryView> qualifying = candidates.stream()
				.map(property -> toGuestQualifiedView(property,
						roomTypesByProperty.getOrDefault(property.getId(), List.of()), numberOfGuests))
				.flatMap(Optional::stream)
				.toList();

		return pageOf(qualifying, page, size);
	}

	/**
	 * Availability depends on per-night occupancy, which SQL cannot express without a
	 * night-by-night join, so the candidates are filtered in memory and only then
	 * paged — the page contents, totalElements and totalPages all describe the
	 * filtered set.
	 */
	private PropertyDiscoveryPage discoverAvailable(String cityFilter, int page, int size, LocalDate checkIn,
			LocalDate checkOut, Integer numberOfGuests) {
		List<Property> candidates = propertyRepository.findForDiscovery(cityFilter, Pageable.unpaged()).getContent();
		if (candidates.isEmpty()) {
			return new PropertyDiscoveryPage(List.of(), page, size, 0, 0);
		}

		loadPropertyAmenities(candidates);
		Map<UUID, List<RoomType>> roomTypesByProperty = loadRoomTypes(candidates);
		Map<UUID, List<Booking>> bookingsByRoomType = loadOverlappingBookings(roomTypesByProperty, checkIn, checkOut);

		List<PropertyDiscoveryView> available = candidates.stream()
				.map(property -> toAvailableView(property, roomTypesByProperty, bookingsByRoomType, checkIn, checkOut,
						numberOfGuests))
				.flatMap(Optional::stream)
				.toList();

		return pageOf(available, page, size);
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
		return view(property, roomTypes.stream().map(PropertyDiscoveryService::toRoomTypeView).toList());
	}

	/** Empty when the property has no room type with a free room, so it drops out of the page. */
	private Optional<PropertyDiscoveryView> toAvailableView(Property property, Map<UUID, List<RoomType>> roomTypesByProperty,
			Map<UUID, List<Booking>> bookingsByRoomType, LocalDate checkIn, LocalDate checkOut, Integer numberOfGuests) {
		List<RoomTypeView> availableRoomTypes = roomTypesByProperty
				.getOrDefault(property.getId(), List.of())
				.stream()
				.filter(roomType -> availabilityService.availableRoomsFor(roomType, property.getStatus(),
						bookingsByRoomType.getOrDefault(roomType.getId(), List.of()), checkIn, checkOut)
						>= minimumRooms(numberOfGuests, roomType))
				.map(PropertyDiscoveryService::toRoomTypeView)
				.toList();
		if (availableRoomTypes.isEmpty()) {
			return Optional.empty();
		}
		return Optional.of(view(property, availableRoomTypes));
	}

	/** Empty when no room type has the capacity to host the party. */
	private static Optional<PropertyDiscoveryView> toGuestQualifiedView(Property property, List<RoomType> roomTypes,
			int numberOfGuests) {
		List<RoomTypeView> qualifyingRoomTypes = roomTypes.stream()
				.filter(roomType -> roomType.getTotalRooms() >= requiredRooms(numberOfGuests,
						roomType.getMaxOccupancy()))
				.map(PropertyDiscoveryService::toRoomTypeView)
				.toList();
		if (qualifyingRoomTypes.isEmpty()) {
			return Optional.empty();
		}
		return Optional.of(view(property, qualifyingRoomTypes));
	}

	private static PropertyDiscoveryView view(Property property, List<RoomTypeView> roomTypes) {
		return new PropertyDiscoveryView(property.getId(), property.getName(), property.getDescription(),
				property.getLocation(), property.getAmenities(), roomTypes);
	}

	/** Rooms the party needs in one room type; at least one when no party size was given. */
	private static int minimumRooms(Integer numberOfGuests, RoomType roomType) {
		return numberOfGuests == null ? 1 : requiredRooms(numberOfGuests, roomType.getMaxOccupancy());
	}

	/** Ceiling of guests / occupancy, kept in integer arithmetic. */
	private static int requiredRooms(int numberOfGuests, int maxOccupancy) {
		return 1 + (numberOfGuests - 1) / maxOccupancy;
	}

	private static PropertyDiscoveryPage pageOf(List<PropertyDiscoveryView> views, int page, int size) {
		List<PropertyDiscoveryView> sorted = views.stream().sorted(NAME_THEN_ID).toList();
		int from = (int) Math.min((long) page * size, sorted.size());
		int to = Math.min(from + size, sorted.size());
		int totalPages = sorted.isEmpty() ? 0 : (int) Math.ceil((double) sorted.size() / size);

		return new PropertyDiscoveryPage(List.copyOf(sorted.subList(from, to)), page, size, sorted.size(), totalPages);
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
