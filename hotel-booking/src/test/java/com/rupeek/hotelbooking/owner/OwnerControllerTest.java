package com.rupeek.hotelbooking.owner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import com.rupeek.hotelbooking.owner.exception.OwnerAlreadyExistsException;

class OwnerControllerTest {

	private static final UUID OWNER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");

	private static final String REGISTRATION_BODY = """
			{
			  "name": "Asha Rao",
			  "email": "asha.rao@example.com",
			  "phone": "+919000000001"
			}
			""";

	private OwnerService ownerService;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		ownerService = mock(OwnerService.class);
		LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
		validator.afterPropertiesSet();

		mockMvc = MockMvcBuilders.standaloneSetup(new OwnerController(ownerService))
				.setControllerAdvice(new ApiExceptionHandler())
				.setValidator(validator)
				.build();
	}

	private static Owner persistedOwner(String name, String email, String phone) {
		Owner owner = new Owner(name, email, phone);
		ReflectionTestUtils.setField(owner, "id", OWNER_ID);
		return owner;
	}

	@Test
	void shouldRegisterTheOwner() throws Exception {
		when(ownerService.createOwner(any(), any(), any()))
				.thenReturn(persistedOwner("Asha Rao", "asha.rao@example.com", "+919000000001"));

		mockMvc.perform(post("/owners")
						.contentType(MediaType.APPLICATION_JSON)
						.content(REGISTRATION_BODY))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").value(OWNER_ID.toString()))
				.andExpect(jsonPath("$.name").value("Asha Rao"))
				.andExpect(jsonPath("$.email").value("asha.rao@example.com"))
				.andExpect(jsonPath("$.phone").value("+919000000001"));

		ArgumentCaptor<String> name = ArgumentCaptor.forClass(String.class);
		ArgumentCaptor<String> email = ArgumentCaptor.forClass(String.class);
		ArgumentCaptor<String> phone = ArgumentCaptor.forClass(String.class);
		verify(ownerService).createOwner(name.capture(), email.capture(), phone.capture());
		assertEquals("Asha Rao", name.getValue(), "the controller passes the request through untouched");
		assertEquals("asha.rao@example.com", email.getValue());
		assertEquals("+919000000001", phone.getValue());
	}

	@Test
	void shouldEchoTheNormalizedOwnerReturnedByTheDomain() throws Exception {
		when(ownerService.createOwner(any(), any(), any()))
				.thenReturn(persistedOwner("Asha Rao", "asha.rao@example.com", "+919000000001"));

		mockMvc.perform(post("/owners")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "name": "  Asha Rao  ",
								  "email": "asha.rao@example.com",
								  "phone": "+919000000001"
								}
								"""))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.name").value("Asha Rao"))
				.andExpect(jsonPath("$.email").value("asha.rao@example.com"));
	}

	@Test
	void shouldReturn400WhenTheNameIsBlank() throws Exception {
		mockMvc.perform(post("/owners")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "name": "   ",
								  "email": "asha.rao@example.com",
								  "phone": "+919000000001"
								}
								"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400));
	}

	@Test
	void shouldReturn400WhenTheEmailIsMalformed() throws Exception {
		mockMvc.perform(post("/owners")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "name": "Asha Rao",
								  "email": "not-an-email",
								  "phone": "+919000000001"
								}
								"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400));
	}

	@Test
	void shouldReturn400WhenThePhoneIsNotE164() throws Exception {
		mockMvc.perform(post("/owners")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "name": "Asha Rao",
								  "email": "asha.rao@example.com",
								  "phone": "+91 90000 00001"
								}
								"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400));
	}

	@Test
	void shouldReturn400WhenFieldsAreMissing() throws Exception {
		mockMvc.perform(post("/owners")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400));
	}

	@Test
	void shouldReturn409WhenTheEmailAlreadyExists() throws Exception {
		when(ownerService.createOwner(any(), any(), any()))
				.thenThrow(new OwnerAlreadyExistsException("Owner already exists with email: asha.rao@example.com"));

		mockMvc.perform(post("/owners")
						.contentType(MediaType.APPLICATION_JSON)
						.content(REGISTRATION_BODY))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409))
				.andExpect(jsonPath("$.message").value("Owner already exists with email: asha.rao@example.com"));
	}
}
