package com.rupeek.hotelbooking.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import com.rupeek.hotelbooking.availability.AvailabilityService;
import com.rupeek.hotelbooking.booking.Booking;
import com.rupeek.hotelbooking.booking.BookingRepository;
import com.rupeek.hotelbooking.common.persistence.JpaAuditingConfig;
import com.rupeek.hotelbooking.discovery.dto.PropertyDiscoveryPage;
import com.rupeek.hotelbooking.discovery.dto.PropertyDiscoveryView;
import com.rupeek.hotelbooking.discovery.dto.RoomTypeView;
import com.rupeek.hotelbooking.domain.common.Amenity;
import com.rupeek.hotelbooking.domain.common.Location;
import com.rupeek.hotelbooking.domain.common.Money;
import com.rupeek.hotelbooking.property.Property;
import com.rupeek.hotelbooking.property.PropertyRepository;
import com.rupeek.hotelbooking.property.PropertyStatus;
import com.rupeek.hotelbooking.roomtype.RoomType;
import com.rupeek.hotelbooking.roomtype.RoomTypeRepository;
import com.rupeek.hotelbooking.roomtype.RoomTypeStatus;

@DataJpaTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@Import({ JpaAuditingConfig.class, PropertyDiscoveryService.class, AvailabilityService.class })
class PropertyDiscoveryRepositoryTest {

	private static final UUID OWNER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");

	private static final LocalDate REQUESTED_CHECK_IN = LocalDate.of(2026, 1, 10);
	private static final LocalDate REQUESTED_CHECK_OUT = LocalDate.of(2026, 1, 13);

	@Autowired
	private PropertyRepository propertyRepository;

	@Autowired
	private RoomTypeRepository roomTypeRepository;

	@Autowired
	private BookingRepository bookingRepository;

	@Autowired
	private PropertyDiscoveryService discoveryService;

	@Autowired
	private EntityManagerFactory entityManagerFactory;

	@Autowired
	private EntityManager entityManager;

	@Test
	void shouldReturnOnlyActivePropertiesWithActiveRoomTypes() {
		UUID active = persistProperty("Alpha", "Bengaluru", PropertyStatus.ACTIVE);
		persistRoomType(active, "Standard", RoomTypeStatus.ACTIVE);

		UUID inactive = persistProperty("Bravo", "Bengaluru", PropertyStatus.INACTIVE);
		persistRoomType(inactive, "Standard", RoomTypeStatus.ACTIVE);

		PropertyDiscoveryPage result = discoveryService.discover(null, 0, 20);

		assertEquals(List.of("Alpha"), result.content().stream().map(PropertyDiscoveryView::name).toList());
		assertEquals(1, result.totalElements());
	}

	@Test
	void shouldExcludeActivePropertiesWithoutActiveRoomTypes() {
		UUID onlyInactiveRoomType = persistProperty("Alpha", "Bengaluru", PropertyStatus.ACTIVE);
		persistRoomType(onlyInactiveRoomType, "Standard", RoomTypeStatus.INACTIVE);

		persistProperty("Bravo", "Bengaluru", PropertyStatus.ACTIVE);

		UUID eligible = persistProperty("Charlie", "Bengaluru", PropertyStatus.ACTIVE);
		persistRoomType(eligible, "Standard", RoomTypeStatus.ACTIVE);

		PropertyDiscoveryPage result = discoveryService.discover(null, 0, 20);

		assertEquals(List.of("Charlie"), result.content().stream().map(PropertyDiscoveryView::name).toList());
	}

	@Test
	void shouldReturnOnlyActiveRoomTypesInNestedResponse() {
		UUID propertyId = persistProperty("Alpha", "Bengaluru", PropertyStatus.ACTIVE);
		persistRoomType(propertyId, "Standard", RoomTypeStatus.ACTIVE);
		persistRoomType(propertyId, "Retired", RoomTypeStatus.INACTIVE);

		PropertyDiscoveryPage result = discoveryService.discover(null, 0, 20);

		assertEquals(List.of("Standard"),
				result.content().get(0).roomTypes().stream().map(RoomTypeView::name).toList());
	}

	@Test
	void shouldFilterByCityCaseInsensitively() {
		UUID bengaluru = persistProperty("Alpha", "Bengaluru", PropertyStatus.ACTIVE);
		persistRoomType(bengaluru, "Standard", RoomTypeStatus.ACTIVE);

		UUID mumbai = persistProperty("Bravo", "Mumbai", PropertyStatus.ACTIVE);
		persistRoomType(mumbai, "Standard", RoomTypeStatus.ACTIVE);

		assertEquals(List.of("Alpha"), namesForCity("bengaluru"));
		assertEquals(List.of("Alpha"), namesForCity("BENGALURU"));
		assertEquals(List.of("Bravo"), namesForCity("Mumbai"));
	}

	@Test
	void shouldPaginateAndSortByNameAscending() {
		persistActivePropertyWithRoomType("Charlie");
		persistActivePropertyWithRoomType("Alpha");
		persistActivePropertyWithRoomType("Bravo");

		PropertyDiscoveryPage firstPage = discoveryService.discover(null, 0, 2);
		PropertyDiscoveryPage secondPage = discoveryService.discover(null, 1, 2);

		assertEquals(List.of("Alpha", "Bravo"), firstPage.content().stream().map(PropertyDiscoveryView::name).toList());
		assertEquals(List.of("Charlie"), secondPage.content().stream().map(PropertyDiscoveryView::name).toList());
		assertEquals(3, secondPage.totalElements());
		assertEquals(2, secondPage.totalPages());
	}

	@Test
	void shouldReportTotalAfterCityFiltering() {
		persistActivePropertyWithRoomType("Alpha", "Bengaluru");
		persistActivePropertyWithRoomType("Bravo", "Bengaluru");
		persistActivePropertyWithRoomType("Charlie", "Bengaluru");
		persistActivePropertyWithRoomType("Delta", "Mumbai");

		PropertyDiscoveryPage result = discoveryService.discover("Bengaluru", 0, 1);

		assertEquals(3, result.totalElements());
		assertEquals(3, result.totalPages());
		assertEquals(1, result.content().size());
	}

	@Test
	void shouldReturnEmptyPageWhenNoPropertyMatches() {
		persistActivePropertyWithRoomType("Alpha");

		PropertyDiscoveryPage result = discoveryService.discover("Nowhere", 0, 20);

		assertTrue(result.content().isEmpty());
		assertEquals(0, result.totalElements());
		assertEquals(0, result.totalPages());
	}

	@Test
	void shouldGroupMultipleRoomTypesUnderTheCorrectProperty() {
		UUID alpha = persistProperty("Alpha", "Bengaluru", PropertyStatus.ACTIVE);
		persistRoomType(alpha, "Standard", RoomTypeStatus.ACTIVE);
		persistRoomType(alpha, "Deluxe", RoomTypeStatus.ACTIVE);

		UUID bravo = persistProperty("Bravo", "Bengaluru", PropertyStatus.ACTIVE);
		persistRoomType(bravo, "Suite", RoomTypeStatus.ACTIVE);

		PropertyDiscoveryPage result = discoveryService.discover(null, 0, 20);

		PropertyDiscoveryView alphaView = viewNamed(result, "Alpha");
		PropertyDiscoveryView bravoView = viewNamed(result, "Bravo");

		assertEquals(List.of("Standard", "Deluxe"), alphaView.roomTypes().stream().map(RoomTypeView::name).toList());
		assertEquals(List.of("Suite"), bravoView.roomTypes().stream().map(RoomTypeView::name).toList());
	}

	@Test
	void shouldOrderSameNamedPropertiesByIdForStablePagination() {
		persistActivePropertyWithRoomType("Same");
		persistActivePropertyWithRoomType("Same");
		persistActivePropertyWithRoomType("Same");

		List<UUID> firstPage = ids(discoveryService.discover(null, 0, 2));
		List<UUID> secondPage = ids(discoveryService.discover(null, 1, 2));
		List<UUID> repeatedFirstPage = ids(discoveryService.discover(null, 0, 2));
		List<UUID> repeatedSecondPage = ids(discoveryService.discover(null, 1, 2));

		assertEquals(2, firstPage.size());
		assertEquals(1, secondPage.size());
		// Equal names must not let a property cross pages or repeat.
		assertEquals(3, Set.copyOf(Stream.concat(firstPage.stream(), secondPage.stream()).toList()).size());
		// The id tie-break makes the order deterministic rather than dependent on row order.
		assertEquals(firstPage, repeatedFirstPage);
		assertEquals(secondPage, repeatedSecondPage);
	}

	@Test
	void shouldLoadAmenitiesWithoutAQueryPerProperty() {
		for (int i = 0; i < 10; i++) {
			persistActivePropertyWithRoomType("Hotel " + i);
		}
		// Detach so the amenities are genuinely lazy when discovery reloads the page.
		entityManager.flush();
		entityManager.clear();

		Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
		statistics.setStatisticsEnabled(true);
		statistics.clear();

		PropertyDiscoveryPage result = discoveryService.discover(null, 0, 20);

		assertEquals(10, result.content().size());
		assertTrue(result.content().stream().allMatch(view -> view.amenities().contains(Amenity.WIFI)));

		// Page select + one amenity load + one room-type load. A per-property amenity
		// load would push this to ~12 for ten properties.
		long queries = statistics.getPrepareStatementCount();
		assertTrue(queries > 0 && queries <= 5,
				"expected a constant, small query count but was " + queries);
	}

	private static List<UUID> ids(PropertyDiscoveryPage page) {
		return page.content().stream().map(PropertyDiscoveryView::id).toList();
	}

	// --- Guest-count filtering ----------------------------------------------

	@Test
	void shouldExcludeRoomTypesWithInsufficientInventoryForTheParty() {
		UUID propertyId = persistProperty("Alpha", "Bengaluru", PropertyStatus.ACTIVE);
		UUID roomTypeId = persistRoomType(propertyId, "Standard", RoomTypeStatus.ACTIVE, 2, 2);
		// One of the two rooms is held, so the party of three (needing two) cannot fit.
		persistInventoryConsumingBooking(roomTypeId, REQUESTED_CHECK_IN, REQUESTED_CHECK_OUT, 1);

		PropertyDiscoveryPage result = discoveryService.discover(null, 0, 20, REQUESTED_CHECK_IN,
				REQUESTED_CHECK_OUT, 3);

		assertTrue(result.content().isEmpty());
		assertEquals(0, result.totalElements());
	}

	@Test
	void shouldIncludeRoomTypesWithEnoughInventoryForTheParty() {
		UUID propertyId = persistProperty("Alpha", "Bengaluru", PropertyStatus.ACTIVE);
		persistRoomType(propertyId, "Standard", RoomTypeStatus.ACTIVE, 2, 2);

		// Both rooms are free, exactly what the party of three needs.
		PropertyDiscoveryPage result = discoveryService.discover(null, 0, 20, REQUESTED_CHECK_IN,
				REQUESTED_CHECK_OUT, 3);

		assertEquals(List.of("Alpha"), result.content().stream().map(PropertyDiscoveryView::name).toList());
	}

	@Test
	void shouldFilterUndatedDiscoveryByCapacityWithoutClaimingInventory() {
		UUID small = persistProperty("Alpha", "Bengaluru", PropertyStatus.ACTIVE);
		persistRoomType(small, "Standard", RoomTypeStatus.ACTIVE, 1, 2);

		UUID large = persistProperty("Bravo", "Bengaluru", PropertyStatus.ACTIVE);
		persistRoomType(large, "Standard", RoomTypeStatus.ACTIVE, 2, 2);

		// Three guests in 2-person rooms need two rooms; only Bravo sells that many.
		PropertyDiscoveryPage result = discoveryService.discover(null, 0, 20, null, null, 3);

		assertEquals(List.of("Bravo"), result.content().stream().map(PropertyDiscoveryView::name).toList());
	}

	// --- Date-based discovery -----------------------------------------------

	@Test
	void shouldReturnOnlyPropertiesWithAvailableRoomTypesForDates() {
		persistRoomType(persistProperty("Alpha", "Bengaluru", PropertyStatus.ACTIVE), "Standard",
				RoomTypeStatus.ACTIVE);

		UUID fullyBooked = persistRoomType(persistProperty("Bravo", "Bengaluru", PropertyStatus.ACTIVE), "Standard",
				RoomTypeStatus.ACTIVE);
		persistInventoryConsumingBooking(fullyBooked, REQUESTED_CHECK_IN, REQUESTED_CHECK_OUT, 5);

		PropertyDiscoveryPage result = discoveryService.discover(null, 0, 20, REQUESTED_CHECK_IN, REQUESTED_CHECK_OUT);

		assertEquals(List.of("Alpha"), result.content().stream().map(PropertyDiscoveryView::name).toList());
		assertEquals(1, result.totalElements());
	}

	@Test
	void shouldExcludeUnavailableRoomTypesFromNestedResponseForDates() {
		UUID propertyId = persistProperty("Alpha", "Bengaluru", PropertyStatus.ACTIVE);
		persistRoomType(propertyId, "Standard", RoomTypeStatus.ACTIVE);
		UUID deluxe = persistRoomType(propertyId, "Deluxe", RoomTypeStatus.ACTIVE);
		persistInventoryConsumingBooking(deluxe, REQUESTED_CHECK_IN, REQUESTED_CHECK_OUT, 5);

		PropertyDiscoveryPage result = discoveryService.discover(null, 0, 20, REQUESTED_CHECK_IN, REQUESTED_CHECK_OUT);

		assertEquals(List.of("Standard"),
				viewNamed(result, "Alpha").roomTypes().stream().map(RoomTypeView::name).toList());
	}

	@Test
	void shouldComputePaginationAfterAvailabilityFiltering() {
		persistActivePropertyWithRoomType("Alpha");
		persistActivePropertyWithRoomType("Charlie");
		UUID bravo = persistRoomType(persistProperty("Bravo", "Bengaluru", PropertyStatus.ACTIVE), "Standard",
				RoomTypeStatus.ACTIVE);
		persistInventoryConsumingBooking(bravo, REQUESTED_CHECK_IN, REQUESTED_CHECK_OUT, 5);

		PropertyDiscoveryPage result = discoveryService.discover(null, 0, 1, REQUESTED_CHECK_IN, REQUESTED_CHECK_OUT);

		assertEquals(List.of("Alpha"), result.content().stream().map(PropertyDiscoveryView::name).toList());
		assertEquals(2, result.totalElements());
		assertEquals(2, result.totalPages());
	}

	@Test
	void shouldApplyCityFilterForDateBasedDiscovery() {
		persistActivePropertyWithRoomType("Alpha", "Bengaluru");
		persistActivePropertyWithRoomType("Bravo", "Mumbai");

		PropertyDiscoveryPage result = discoveryService.discover("bengaluru", 0, 20, REQUESTED_CHECK_IN,
				REQUESTED_CHECK_OUT);

		assertEquals(List.of("Alpha"), result.content().stream().map(PropertyDiscoveryView::name).toList());
	}

	private List<String> namesForCity(String city) {
		return discoveryService.discover(city, 0, 20).content().stream().map(PropertyDiscoveryView::name).toList();
	}

	private static PropertyDiscoveryView viewNamed(PropertyDiscoveryPage page, String name) {
		return page.content().stream()
				.filter(view -> view.name().equals(name))
				.findFirst()
				.orElseThrow(() -> new AssertionError("No property named " + name));
	}

	private UUID persistActivePropertyWithRoomType(String name) {
		return persistActivePropertyWithRoomType(name, "Bengaluru");
	}

	private UUID persistActivePropertyWithRoomType(String name, String city) {
		UUID propertyId = persistProperty(name, city, PropertyStatus.ACTIVE);
		persistRoomType(propertyId, "Standard", RoomTypeStatus.ACTIVE);
		return propertyId;
	}

	private UUID persistProperty(String name, String city, PropertyStatus status) {
		Property property = new Property(OWNER_ID, name, name + " description",
				new Location("1 MG Road", city, "Karnataka", "India", "560001"), Set.of(Amenity.WIFI), status);
		return propertyRepository.saveAndFlush(property).getId();
	}

	private UUID persistRoomType(UUID propertyId, String name, RoomTypeStatus status) {
		return persistRoomType(propertyId, name, status, 5, 2);
	}

	private UUID persistRoomType(UUID propertyId, String name, RoomTypeStatus status, int totalRooms,
			int maxOccupancy) {
		RoomType roomType = new RoomType(propertyId, name, name + " description", totalRooms, maxOccupancy,
				Money.of(new BigDecimal("1000.00")), Set.of(Amenity.GYM), status);
		return roomTypeRepository.saveAndFlush(roomType).getId();
	}

	/** New bookings default to PENDING_PAYMENT, which consumes inventory. */
	private void persistInventoryConsumingBooking(UUID roomTypeId, LocalDate checkIn, LocalDate checkOut,
			int numberOfRooms) {
		Booking booking = new Booking(roomTypeId, checkIn, checkOut, numberOfRooms, 1,
				Money.of(new BigDecimal("1000.00")));
		bookingRepository.saveAndFlush(booking);
	}
}
