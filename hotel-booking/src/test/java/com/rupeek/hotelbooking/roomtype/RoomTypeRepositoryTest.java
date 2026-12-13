package com.rupeek.hotelbooking.roomtype;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import com.rupeek.hotelbooking.common.persistence.JpaAuditingConfig;
import com.rupeek.hotelbooking.domain.common.Money;

/*
 * @DataJpaTest boots only the JPA slice against an embedded H2 database and rolls
 * back each test. JpaAuditingConfig is imported explicitly because @DataJpaTest does
 * not load regular @Configuration classes, and the audit timestamps are NOT NULL.
 */
@DataJpaTest
@Import(JpaAuditingConfig.class)
class RoomTypeRepositoryTest {

	@Autowired
	private RoomTypeRepository roomTypeRepository;

	@Test
	void persistsAndRetrievesRoomType() {
		UUID propertyId = UUID.randomUUID();
		RoomType saved = roomTypeRepository.save(roomType(propertyId, "Deluxe"));

		assertNotNull(saved.getId());
		RoomType found = roomTypeRepository.findById(saved.getId()).orElseThrow();
		assertEquals("Deluxe", found.getName());
		assertEquals(propertyId, found.getPropertyId());
	}

	@Test
	void detectsNameCaseInsensitivelyWithinSameProperty() {
		UUID propertyId = UUID.randomUUID();
		roomTypeRepository.saveAndFlush(roomType(propertyId, "Deluxe"));

		assertTrue(roomTypeRepository.existsByPropertyIdAndNameIgnoreCase(propertyId, "Deluxe"));
		assertTrue(roomTypeRepository.existsByPropertyIdAndNameIgnoreCase(propertyId, "deluxe"));
		assertTrue(roomTypeRepository.existsByPropertyIdAndNameIgnoreCase(propertyId, "DELUXE"));
	}

	@Test
	void doesNotTreatSameNameUnderDifferentPropertyAsDuplicate() {
		roomTypeRepository.saveAndFlush(roomType(UUID.randomUUID(), "Deluxe"));

		assertFalse(roomTypeRepository.existsByPropertyIdAndNameIgnoreCase(UUID.randomUUID(), "Deluxe"));
	}

	@Test
	void idNotExcludesGivenRoomTypeButDetectsAnotherMatchingRoomType() {
		UUID propertyId = UUID.randomUUID();
		RoomType original = roomTypeRepository.saveAndFlush(roomType(propertyId, "Deluxe"));
		RoomType duplicate = roomTypeRepository.saveAndFlush(roomType(propertyId, "deluxe"));

		assertTrue(roomTypeRepository.existsByPropertyIdAndNameIgnoreCaseAndIdNot(
				propertyId, "Deluxe", original.getId()));
		assertTrue(roomTypeRepository.existsByPropertyIdAndNameIgnoreCaseAndIdNot(
				propertyId, "DELUXE", duplicate.getId()));
	}

	@Test
	void idNotReturnsFalseWhenTheOnlyMatchIsTheExcludedRoomType() {
		UUID propertyId = UUID.randomUUID();
		RoomType only = roomTypeRepository.saveAndFlush(roomType(propertyId, "Suite"));

		assertFalse(roomTypeRepository.existsByPropertyIdAndNameIgnoreCaseAndIdNot(
				propertyId, "suite", only.getId()));
	}

	private static RoomType roomType(UUID propertyId, String name) {
		return new RoomType(propertyId, name, null, 1, 1, Money.ofRupees(100), Set.of());
	}
}
