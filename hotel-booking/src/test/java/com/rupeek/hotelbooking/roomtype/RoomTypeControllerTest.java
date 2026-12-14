package com.rupeek.hotelbooking.roomtype;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import com.rupeek.hotelbooking.common.web.ApiExceptionHandler;
import com.rupeek.hotelbooking.domain.common.Amenity;
import com.rupeek.hotelbooking.domain.common.Money;
import com.rupeek.hotelbooking.property.exception.PropertyNotFoundException;
import com.rupeek.hotelbooking.roomtype.dto.CreateRoomTypeRequest;
import com.rupeek.hotelbooking.roomtype.dto.UpdateRoomTypeRequest;
import com.rupeek.hotelbooking.roomtype.exception.RoomTypeAlreadyExistsException;
import com.rupeek.hotelbooking.roomtype.exception.RoomTypeNotFoundException;

class RoomTypeControllerTest {

	private static final UUID PROPERTY_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
	private static final UUID ROOM_TYPE_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");

	/** No propertyId: the property is addressed by the request path. */
	private static final String CREATE_BODY = """
			{
			  "name": "Deluxe",
			  "description": "A spacious room",
			  "totalRooms": 10,
			  "maxOccupancy": 2,
			  "pricePerNight": 1500.00,
			  "amenities": ["WIFI"]
			}
			""";

	private static final String UPDATE_BODY = """
			{
			  "name": "Deluxe Suite",
			  "description": "An even more spacious room",
			  "totalRooms": 12,
			  "maxOccupancy": 3,
			  "pricePerNight": 2500.00,
			  "amenities": ["WIFI", "GYM"]
			}
			""";

	private RoomTypeService roomTypeService;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		roomTypeService = mock(RoomTypeService.class);
		LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
		validator.afterPropertiesSet();

		mockMvc = MockMvcBuilders.standaloneSetup(new RoomTypeController(roomTypeService))
				.setControllerAdvice(new ApiExceptionHandler())
				.setValidator(validator)
				.build();
	}

	private static RoomType persistedRoomType(String name, RoomTypeStatus status) {
		RoomType roomType = new RoomType(PROPERTY_ID, name, "A spacious room", 10, 2,
				Money.of(new BigDecimal("1500.00")), Set.of(Amenity.WIFI), status);
		ReflectionTestUtils.setField(roomType, "id", ROOM_TYPE_ID);
		return roomType;
	}

	@Test
	void shouldCreateTheRoomTypeForThePropertyInThePathWithoutABodyPropertyId() throws Exception {
		when(roomTypeService.createRoomType(any(CreateRoomTypeRequest.class)))
				.thenReturn(persistedRoomType("Deluxe", RoomTypeStatus.ACTIVE));

		mockMvc.perform(post("/properties/{propertyId}/room-types", PROPERTY_ID)
						.contentType(MediaType.APPLICATION_JSON)
						.content(CREATE_BODY))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").value(ROOM_TYPE_ID.toString()))
				.andExpect(jsonPath("$.propertyId").value(PROPERTY_ID.toString()))
				.andExpect(jsonPath("$.name").value("Deluxe"))
				.andExpect(jsonPath("$.totalRooms").value(10))
				.andExpect(jsonPath("$.pricePerNight.amount").exists())
				.andExpect(jsonPath("$.status").value("ACTIVE"));

		ArgumentCaptor<CreateRoomTypeRequest> captor = ArgumentCaptor.forClass(CreateRoomTypeRequest.class);
		verify(roomTypeService).createRoomType(captor.capture());
		assertEquals(PROPERTY_ID, captor.getValue().propertyId(), "the path property is passed to the service");
		assertEquals("Deluxe", captor.getValue().name());
		assertEquals(10, captor.getValue().totalRooms());
	}

	@Test
	void shouldReturnTheUpdatedRoomType() throws Exception {
		when(roomTypeService.updateRoomType(any(), any(UpdateRoomTypeRequest.class)))
				.thenReturn(persistedRoomType("Deluxe Suite", RoomTypeStatus.ACTIVE));

		mockMvc.perform(put("/room-types/{roomTypeId}", ROOM_TYPE_ID)
						.contentType(MediaType.APPLICATION_JSON)
						.content(UPDATE_BODY))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("Deluxe Suite"));
	}

	@Test
	void shouldActivateTheRoomType() throws Exception {
		when(roomTypeService.activateRoomType(ROOM_TYPE_ID))
				.thenReturn(persistedRoomType("Deluxe", RoomTypeStatus.ACTIVE));

		mockMvc.perform(patch("/room-types/{roomTypeId}/activate", ROOM_TYPE_ID))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("ACTIVE"));
	}

	@Test
	void shouldDeactivateTheRoomType() throws Exception {
		when(roomTypeService.deactivateRoomType(ROOM_TYPE_ID))
				.thenReturn(persistedRoomType("Deluxe", RoomTypeStatus.INACTIVE));

		mockMvc.perform(patch("/room-types/{roomTypeId}/deactivate", ROOM_TYPE_ID))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("INACTIVE"));
	}

	@Test
	void shouldReturn400WhenTheCreateBodyIsInvalid() throws Exception {
		String bodyWithoutPrice = """
				{
				  "name": "Deluxe",
				  "totalRooms": 10,
				  "maxOccupancy": 2
				}
				""";

		mockMvc.perform(post("/properties/{propertyId}/room-types", PROPERTY_ID)
						.contentType(MediaType.APPLICATION_JSON)
						.content(bodyWithoutPrice))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400));
	}

	@Test
	void shouldReturn400WhenTheUpdateBodyIsInvalid() throws Exception {
		String bodyWithBlankNameAndNegativeRooms = """
				{
				  "name": "   ",
				  "totalRooms": -1,
				  "maxOccupancy": 2,
				  "pricePerNight": 1500.00
				}
				""";

		mockMvc.perform(put("/room-types/{roomTypeId}", ROOM_TYPE_ID)
						.contentType(MediaType.APPLICATION_JSON)
						.content(bodyWithBlankNameAndNegativeRooms))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400));
	}

	@Test
	void shouldReturn404WhenThePropertyDoesNotExist() throws Exception {
		when(roomTypeService.createRoomType(any(CreateRoomTypeRequest.class)))
				.thenThrow(new PropertyNotFoundException(PROPERTY_ID));

		mockMvc.perform(post("/properties/{propertyId}/room-types", PROPERTY_ID)
						.contentType(MediaType.APPLICATION_JSON)
						.content(CREATE_BODY))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404))
				.andExpect(jsonPath("$.message").value("Property not found with id: " + PROPERTY_ID));
	}

	@Test
	void shouldReturn404WhenTheRoomTypeDoesNotExist() throws Exception {
		when(roomTypeService.updateRoomType(any(), any(UpdateRoomTypeRequest.class)))
				.thenThrow(new RoomTypeNotFoundException(ROOM_TYPE_ID));
		when(roomTypeService.activateRoomType(ROOM_TYPE_ID)).thenThrow(new RoomTypeNotFoundException(ROOM_TYPE_ID));

		mockMvc.perform(put("/room-types/{roomTypeId}", ROOM_TYPE_ID)
						.contentType(MediaType.APPLICATION_JSON)
						.content(UPDATE_BODY))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404));

		mockMvc.perform(patch("/room-types/{roomTypeId}/activate", ROOM_TYPE_ID))
				.andExpect(status().isNotFound());
	}

	@Test
	void shouldReturn409WhenTheRoomTypeNameAlreadyExists() throws Exception {
		when(roomTypeService.createRoomType(any(CreateRoomTypeRequest.class)))
				.thenThrow(new RoomTypeAlreadyExistsException(PROPERTY_ID, "Deluxe"));

		mockMvc.perform(post("/properties/{propertyId}/room-types", PROPERTY_ID)
						.contentType(MediaType.APPLICATION_JSON)
						.content(CREATE_BODY))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409))
				.andExpect(jsonPath("$.message").value(
						"Room type already exists with name: Deluxe for property: " + PROPERTY_ID));
	}
}
