package com.rupeek.hotelbooking.booking;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import com.rupeek.hotelbooking.booking.dto.CreateBookingRequest;
import com.rupeek.hotelbooking.common.web.ApiExceptionHandler;
import com.rupeek.hotelbooking.domain.common.Money;
import com.rupeek.hotelbooking.property.exception.PropertyNotFoundException;
import com.rupeek.hotelbooking.roomtype.exception.RoomTypeNotFoundException;

class BookingControllerTest {

	private static final UUID ROOM_TYPE_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");

	private static final String VALID_BODY = """
			{
			  "roomTypeId": "33333333-3333-3333-3333-333333333333",
			  "checkInDate": "2026-01-10",
			  "checkOutDate": "2026-01-13",
			  "numberOfRooms": 2,
			  "numberOfGuests": 3
			}
			""";

	private BookingService bookingService;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		bookingService = mock(BookingService.class);
		LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
		validator.afterPropertiesSet();

		mockMvc = MockMvcBuilders.standaloneSetup(new BookingController(bookingService))
				.setControllerAdvice(new ApiExceptionHandler())
				.setValidator(validator)
				.build();
	}

	private static Booking persistedBooking() {
		Booking booking = new Booking(ROOM_TYPE_ID, LocalDate.of(2026, 1, 10), LocalDate.of(2026, 1, 13), 2, 3,
				Money.of(new BigDecimal("1000.00")));
		ReflectionTestUtils.setField(booking, "id", UUID.fromString("44444444-4444-4444-4444-444444444444"));
		return booking;
	}

	@Test
	void shouldReturnCreatedBooking() throws Exception {
		when(bookingService.createBooking(any(CreateBookingRequest.class))).thenReturn(persistedBooking());

		mockMvc.perform(post("/bookings").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").value("44444444-4444-4444-4444-444444444444"))
				.andExpect(jsonPath("$.status").value("PENDING_PAYMENT"))
				.andExpect(jsonPath("$.totalAmount.amount").exists());
	}

	@Test
	void shouldReturn404WhenRoomTypeIsMissing() throws Exception {
		when(bookingService.createBooking(any(CreateBookingRequest.class)))
				.thenThrow(new RoomTypeNotFoundException(ROOM_TYPE_ID));

		mockMvc.perform(post("/bookings").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404))
				.andExpect(jsonPath("$.message").value("Room type not found with id: " + ROOM_TYPE_ID));
	}

	@Test
	void shouldReturn404WhenPropertyIsMissing() throws Exception {
		when(bookingService.createBooking(any(CreateBookingRequest.class)))
				.thenThrow(new PropertyNotFoundException(UUID.fromString("22222222-2222-2222-2222-222222222222")));

		mockMvc.perform(post("/bookings").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
				.andExpect(status().isNotFound());
	}

	@Test
	void shouldReturn400ForAnInvalidRequest() throws Exception {
		when(bookingService.createBooking(any(CreateBookingRequest.class)))
				.thenThrow(new IllegalArgumentException("check-in date must be before check-out date"));

		mockMvc.perform(post("/bookings").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.message").value("check-in date must be before check-out date"));
	}

	@Test
	void shouldReturn409ForABusinessConflict() throws Exception {
		when(bookingService.createBooking(any(CreateBookingRequest.class)))
				.thenThrow(new IllegalStateException("Only 1 room(s) available but 2 requested"));

		mockMvc.perform(post("/bookings").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409));
	}

	@Test
	void shouldReturn400WhenTheRequestBodyIsInvalid() throws Exception {
		String bodyMissingGuests = """
				{
				  "roomTypeId": "33333333-3333-3333-3333-333333333333",
				  "checkInDate": "2026-01-10",
				  "checkOutDate": "2026-01-13",
				  "numberOfRooms": 2
				}
				""";

		mockMvc.perform(post("/bookings").contentType(MediaType.APPLICATION_JSON).content(bodyMissingGuests))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400));
	}
}
