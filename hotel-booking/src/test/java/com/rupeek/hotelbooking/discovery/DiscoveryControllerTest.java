package com.rupeek.hotelbooking.discovery;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import com.rupeek.hotelbooking.common.web.ApiExceptionHandler;
import com.rupeek.hotelbooking.discovery.dto.PropertyDiscoveryPage;
import com.rupeek.hotelbooking.discovery.dto.PropertyDiscoveryView;
import com.rupeek.hotelbooking.discovery.dto.RoomTypeView;
import com.rupeek.hotelbooking.domain.common.Amenity;
import com.rupeek.hotelbooking.domain.common.Location;
import com.rupeek.hotelbooking.domain.common.Money;

class DiscoveryControllerTest {

	private static final UUID PROPERTY_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
	private static final UUID ROOM_TYPE_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
	private static final Location LOCATION = new Location("1 MG Road", "Bengaluru", "Karnataka", "India", "560001");

	private PropertyDiscoveryService propertyDiscoveryService;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		propertyDiscoveryService = mock(PropertyDiscoveryService.class);
		LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
		validator.afterPropertiesSet();

		mockMvc = MockMvcBuilders.standaloneSetup(new DiscoveryController(propertyDiscoveryService))
				.setControllerAdvice(new ApiExceptionHandler())
				.setValidator(validator)
				.build();
	}

	private static RoomTypeView roomTypeView() {
		return new RoomTypeView(ROOM_TYPE_ID, "Deluxe", "Spacious double room", 2,
				Money.of(new BigDecimal("2500.00")), Set.of(Amenity.WIFI, Amenity.PARKING));
	}

	private static PropertyDiscoveryView propertyView() {
		return new PropertyDiscoveryView(PROPERTY_ID, "Sunrise Hotel", "A quiet hotel near MG Road", LOCATION,
				Set.of(Amenity.WIFI), List.of(roomTypeView()));
	}

	private static PropertyDiscoveryPage page(PropertyDiscoveryView... views) {
		List<PropertyDiscoveryView> content = List.of(views);
		return new PropertyDiscoveryPage(content, 0, 10, content.size(), content.isEmpty() ? 0 : 1);
	}

	private void stubPage(PropertyDiscoveryPage result) {
		when(propertyDiscoveryService.discover(any(), any(), any(), any(), any(), any())).thenReturn(result);
	}

	@Test
	void shouldBrowseWithoutDatesUsingTheDefaultPagination() throws Exception {
		stubPage(page(propertyView()));

		mockMvc.perform(get("/properties"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].name").value("Sunrise Hotel"));

		verify(propertyDiscoveryService).discover(null, 0, 10, null, null, null);
	}

	@Test
	void shouldPassTheCityFilterThrough() throws Exception {
		stubPage(page(propertyView()));

		mockMvc.perform(get("/properties").param("city", "Delhi"))
				.andExpect(status().isOk());

		verify(propertyDiscoveryService).discover("Delhi", 0, 10, null, null, null);
	}

	@Test
	void shouldPassTheDateRangeThrough() throws Exception {
		stubPage(page(propertyView()));

		mockMvc.perform(get("/properties")
						.param("checkIn", "2027-01-10")
						.param("checkOut", "2027-01-12"))
				.andExpect(status().isOk());

		verify(propertyDiscoveryService).discover(null, 0, 10, LocalDate.of(2027, 1, 10), LocalDate.of(2027, 1, 12),
				null);
	}

	@Test
	void shouldPassTheGuestCountThrough() throws Exception {
		stubPage(page(propertyView()));

		mockMvc.perform(get("/properties").param("numberOfGuests", "4"))
				.andExpect(status().isOk());

		verify(propertyDiscoveryService).discover(null, 0, 10, null, null, 4);
	}

	@Test
	void shouldPassTheDateRangeAndGuestCountThroughTogether() throws Exception {
		stubPage(page(propertyView()));

		mockMvc.perform(get("/properties")
						.param("city", "Delhi")
						.param("checkIn", "2027-01-10")
						.param("checkOut", "2027-01-12")
						.param("numberOfGuests", "4")
						.param("page", "1")
						.param("size", "25"))
				.andExpect(status().isOk());

		verify(propertyDiscoveryService).discover("Delhi", 1, 25, LocalDate.of(2027, 1, 10), LocalDate.of(2027, 1, 12),
				4);
	}

	@Test
	void shouldReturnThePropertyAndRoomTypeViewsWithPaginationMetadata() throws Exception {
		stubPage(page(propertyView()));

		mockMvc.perform(get("/properties"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].id").value(PROPERTY_ID.toString()))
				.andExpect(jsonPath("$.content[0].name").value("Sunrise Hotel"))
				.andExpect(jsonPath("$.content[0].description").value("A quiet hotel near MG Road"))
				.andExpect(jsonPath("$.content[0].location.city").value("Bengaluru"))
				.andExpect(jsonPath("$.content[0].amenities[0]").exists())
				.andExpect(jsonPath("$.content[0].roomTypes[0].id").value(ROOM_TYPE_ID.toString()))
				.andExpect(jsonPath("$.content[0].roomTypes[0].name").value("Deluxe"))
				.andExpect(jsonPath("$.content[0].roomTypes[0].maxOccupancy").value(2))
				.andExpect(jsonPath("$.content[0].roomTypes[0].pricePerNight.amount").value(2500.00))
				.andExpect(jsonPath("$.content[0].roomTypes[0].rooms").doesNotExist())
				.andExpect(jsonPath("$.page").value(0))
				.andExpect(jsonPath("$.size").value(10))
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.totalPages").value(1));
	}

	@Test
	void shouldReturnAnEmptyPageWhenNothingMatches() throws Exception {
		stubPage(new PropertyDiscoveryPage(List.of(), 0, 10, 0, 0));

		mockMvc.perform(get("/properties").param("city", "Nowhere"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content").isEmpty())
				.andExpect(jsonPath("$.page").value(0))
				.andExpect(jsonPath("$.size").value(10))
				.andExpect(jsonPath("$.totalElements").value(0))
				.andExpect(jsonPath("$.totalPages").value(0));
	}

	/* The date-pairing, date-order and guest-count rules live in the service; the
	   controller's job is to surface them as 400 in the shared error format. */

	@Test
	void shouldReturn400WhenOnlyTheCheckInDateIsSupplied() throws Exception {
		when(propertyDiscoveryService.discover(any(), any(), any(), any(), any(), any()))
				.thenThrow(new IllegalArgumentException("check-in and check-out dates must be supplied together"));

		mockMvc.perform(get("/properties").param("checkIn", "2027-01-10"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.message")
						.value("check-in and check-out dates must be supplied together"));
	}

	@Test
	void shouldReturn400WhenOnlyTheCheckOutDateIsSupplied() throws Exception {
		when(propertyDiscoveryService.discover(any(), any(), any(), any(), any(), any()))
				.thenThrow(new IllegalArgumentException("check-in and check-out dates must be supplied together"));

		mockMvc.perform(get("/properties").param("checkOut", "2027-01-12"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400));
	}

	@Test
	void shouldReturn400WhenTheCheckOutDateIsNotAfterTheCheckInDate() throws Exception {
		when(propertyDiscoveryService.discover(any(), any(), any(), any(), any(), any()))
				.thenThrow(new IllegalArgumentException("check-in date must be before check-out date"));

		mockMvc.perform(get("/properties")
						.param("checkIn", "2027-01-12")
						.param("checkOut", "2027-01-12"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.message").value("check-in date must be before check-out date"));
	}

	@Test
	void shouldReturn400WhenTheGuestCountIsNotPositive() throws Exception {
		when(propertyDiscoveryService.discover(any(), any(), any(), any(), any(), any()))
				.thenThrow(new IllegalArgumentException("numberOfGuests must be greater than zero"));

		mockMvc.perform(get("/properties").param("numberOfGuests", "0"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.message").value("numberOfGuests must be greater than zero"));
	}

	@Test
	void shouldReturn400WhenThePageIsNegative() throws Exception {
		mockMvc.perform(get("/properties").param("page", "-1"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.message").value("page must not be negative: -1"));

		verifyNoInteractions(propertyDiscoveryService);
	}

	@Test
	void shouldReturn400WhenTheSizeIsNotPositive() throws Exception {
		mockMvc.perform(get("/properties").param("size", "0"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.message").value("size must be greater than zero: 0"));

		verifyNoInteractions(propertyDiscoveryService);
	}
}
