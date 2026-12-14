package com.rupeek.hotelbooking.property;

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

import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import com.rupeek.hotelbooking.common.web.ApiExceptionHandler;
import com.rupeek.hotelbooking.domain.common.Amenity;
import com.rupeek.hotelbooking.domain.common.Location;
import com.rupeek.hotelbooking.property.dto.CreatePropertyRequest;
import com.rupeek.hotelbooking.property.dto.UpdatePropertyRequest;
import com.rupeek.hotelbooking.property.exception.OwnerNotFoundException;
import com.rupeek.hotelbooking.property.exception.PropertyNotFoundException;

import org.mockito.ArgumentCaptor;

class PropertyControllerTest {

	private static final UUID OWNER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
	private static final UUID PROPERTY_ID = UUID.fromString("77777777-7777-7777-7777-777777777777");

	private static final Location LOCATION = new Location("1 MG Road", "Bengaluru", "Karnataka", "India", "560001");

	/** No ownerId: the owner is addressed by the request path. */
	private static final String CREATE_BODY = """
			{
			  "name": "Sunrise Hotel",
			  "description": "A nice place",
			  "location": {
			    "addressLine": "1 MG Road",
			    "city": "Bengaluru",
			    "state": "Karnataka",
			    "country": "India",
			    "postalCode": "560001"
			  },
			  "amenities": ["WIFI"]
			}
			""";

	private static final String UPDATE_BODY = """
			{
			  "name": "Renamed Hotel",
			  "description": "An even nicer place",
			  "location": {
			    "addressLine": "2 MG Road",
			    "city": "Bengaluru",
			    "state": "Karnataka",
			    "country": "India",
			    "postalCode": "560001"
			  },
			  "amenities": ["WIFI", "GYM"]
			}
			""";

	private PropertyService propertyService;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		propertyService = mock(PropertyService.class);
		LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
		validator.afterPropertiesSet();

		mockMvc = MockMvcBuilders.standaloneSetup(new PropertyController(propertyService))
				.setControllerAdvice(new ApiExceptionHandler())
				.setValidator(validator)
				.build();
	}

	private static Property persistedProperty(String name, PropertyStatus status) {
		Property property = new Property(OWNER_ID, name, "A nice place", LOCATION, Set.of(Amenity.WIFI), status);
		ReflectionTestUtils.setField(property, "id", PROPERTY_ID);
		return property;
	}

	@Test
	void shouldCreateThePropertyForTheOwnerInThePathWithoutABodyOwnerId() throws Exception {
		when(propertyService.createProperty(any(CreatePropertyRequest.class)))
				.thenReturn(persistedProperty("Sunrise Hotel", PropertyStatus.ACTIVE));

		mockMvc.perform(post("/owners/{ownerId}/properties", OWNER_ID)
						.contentType(MediaType.APPLICATION_JSON)
						.content(CREATE_BODY))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").value(PROPERTY_ID.toString()))
				.andExpect(jsonPath("$.name").value("Sunrise Hotel"))
				.andExpect(jsonPath("$.status").value("ACTIVE"));

		ArgumentCaptor<CreatePropertyRequest> captor = ArgumentCaptor.forClass(CreatePropertyRequest.class);
		verify(propertyService).createProperty(captor.capture());
		assertEquals(OWNER_ID, captor.getValue().ownerId(), "the path owner is passed to the service");
		assertEquals("Sunrise Hotel", captor.getValue().name());
	}

	@Test
	void shouldReturnTheUpdatedProperty() throws Exception {
		when(propertyService.updateProperty(any(), any(UpdatePropertyRequest.class)))
				.thenReturn(persistedProperty("Renamed Hotel", PropertyStatus.ACTIVE));

		mockMvc.perform(put("/properties/{propertyId}", PROPERTY_ID)
						.contentType(MediaType.APPLICATION_JSON)
						.content(UPDATE_BODY))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("Renamed Hotel"));
	}

	@Test
	void shouldActivateTheProperty() throws Exception {
		when(propertyService.activateProperty(PROPERTY_ID))
				.thenReturn(persistedProperty("Sunrise Hotel", PropertyStatus.ACTIVE));

		mockMvc.perform(patch("/properties/{propertyId}/activate", PROPERTY_ID))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("ACTIVE"));
	}

	@Test
	void shouldDeactivateTheProperty() throws Exception {
		when(propertyService.deactivateProperty(PROPERTY_ID))
				.thenReturn(persistedProperty("Sunrise Hotel", PropertyStatus.INACTIVE));

		mockMvc.perform(patch("/properties/{propertyId}/deactivate", PROPERTY_ID))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("INACTIVE"));
	}

	@Test
	void shouldReturn400WhenTheCreateBodyIsInvalid() throws Exception {
		String bodyWithoutName = """
				{
				  "location": {
				    "addressLine": "1 MG Road",
				    "city": "Bengaluru",
				    "state": "Karnataka",
				    "country": "India",
				    "postalCode": "560001"
				  }
				}
				""";

		mockMvc.perform(post("/owners/{ownerId}/properties", OWNER_ID)
						.contentType(MediaType.APPLICATION_JSON)
						.content(bodyWithoutName))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400));
	}

	@Test
	void shouldReturn400WhenTheUpdateBodyIsInvalid() throws Exception {
		String bodyWithBlankNameAndNoLocation = """
				{
				  "name": "   "
				}
				""";

		mockMvc.perform(put("/properties/{propertyId}", PROPERTY_ID)
						.contentType(MediaType.APPLICATION_JSON)
						.content(bodyWithBlankNameAndNoLocation))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400));
	}

	@Test
	void shouldReturn404WhenTheOwnerDoesNotExist() throws Exception {
		when(propertyService.createProperty(any(CreatePropertyRequest.class)))
				.thenThrow(new OwnerNotFoundException(OWNER_ID));

		mockMvc.perform(post("/owners/{ownerId}/properties", OWNER_ID)
						.contentType(MediaType.APPLICATION_JSON)
						.content(CREATE_BODY))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404))
				.andExpect(jsonPath("$.message").value("Owner not found with id: " + OWNER_ID));
	}

	@Test
	void shouldReturn404WhenThePropertyDoesNotExist() throws Exception {
		when(propertyService.updateProperty(any(), any(UpdatePropertyRequest.class)))
				.thenThrow(new PropertyNotFoundException(PROPERTY_ID));
		when(propertyService.activateProperty(PROPERTY_ID)).thenThrow(new PropertyNotFoundException(PROPERTY_ID));

		mockMvc.perform(put("/properties/{propertyId}", PROPERTY_ID)
						.contentType(MediaType.APPLICATION_JSON)
						.content(UPDATE_BODY))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404));

		mockMvc.perform(patch("/properties/{propertyId}/activate", PROPERTY_ID))
				.andExpect(status().isNotFound());
	}

	@Test
	void shouldReturn409ForABusinessConflict() throws Exception {
		when(propertyService.deactivateProperty(PROPERTY_ID))
				.thenThrow(new IllegalStateException("Property cannot be deactivated"));

		mockMvc.perform(patch("/properties/{propertyId}/deactivate", PROPERTY_ID))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409))
				.andExpect(jsonPath("$.message").value("Property cannot be deactivated"));
	}
}
