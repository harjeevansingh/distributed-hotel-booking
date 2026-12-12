package com.rupeek.hotelbooking.owner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.rupeek.hotelbooking.owner.exception.OwnerAlreadyExistsException;

@ExtendWith(MockitoExtension.class)
class OwnerServiceTest {

	private static final String VALID_PHONE = "+919876543210";

	@Mock
	private OwnerRepository ownerRepository;

	private OwnerService ownerService;

	@BeforeEach
	void setUp() {
		ownerService = new OwnerService(ownerRepository);
	}

	@Test
	void shouldCreateOwner() {
		when(ownerRepository.existsByEmail("jane.doe@example.com")).thenReturn(false);
		when(ownerRepository.save(any(Owner.class))).thenAnswer(invocation -> invocation.getArgument(0));

		Owner created = ownerService.createOwner("  Jane Doe  ", "  Jane.Doe@Example.COM  ", VALID_PHONE);

		assertEquals("Jane Doe", created.getName());
		assertEquals("jane.doe@example.com", created.getEmail());
		assertEquals(VALID_PHONE, created.getPhone());
		verify(ownerRepository).existsByEmail("jane.doe@example.com");
		verify(ownerRepository).save(created);
	}

	@Test
	void shouldReturnTheSavedEntity() {
		Owner persisted = new Owner("Jane Doe", "jane.doe@example.com", VALID_PHONE);
		when(ownerRepository.existsByEmail("jane.doe@example.com")).thenReturn(false);
		when(ownerRepository.save(any(Owner.class))).thenReturn(persisted);

		Owner result = ownerService.createOwner("Jane Doe", "jane.doe@example.com", VALID_PHONE);

		assertSame(persisted, result);
	}

	@Test
	void shouldRejectDuplicateEmail() {
		when(ownerRepository.existsByEmail("jane.doe@example.com")).thenReturn(true);

		OwnerAlreadyExistsException exception = assertThrows(OwnerAlreadyExistsException.class,
				() -> ownerService.createOwner("Jane Doe", "jane.doe@example.com", VALID_PHONE));

		assertEquals("Owner already exists with email: jane.doe@example.com", exception.getMessage());
	}

	@Test
	void shouldNotSaveWhenEmailAlreadyExists() {
		when(ownerRepository.existsByEmail("jane.doe@example.com")).thenReturn(true);

		assertThrows(OwnerAlreadyExistsException.class,
				() -> ownerService.createOwner("Jane Doe", "jane.doe@example.com", VALID_PHONE));

		verify(ownerRepository, never()).save(any(Owner.class));
	}

	@Test
	void shouldNotPersistWhenConstructorInputIsInvalid() {
		assertThrows(IllegalArgumentException.class,
				() -> ownerService.createOwner("Jane Doe", "jane.doe@example.com", "not-a-phone"));

		verifyNoInteractions(ownerRepository);
	}
}
