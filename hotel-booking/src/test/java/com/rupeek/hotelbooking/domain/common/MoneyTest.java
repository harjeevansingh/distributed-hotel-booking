package com.rupeek.hotelbooking.domain.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class MoneyTest {

	// --- Valid construction -------------------------------------------------

	@Test
	void shouldConstructWithValidAmount() {
		Money money = Money.of(new BigDecimal("10.50"));
		assertEquals(new BigDecimal("10.50"), money.amount());
	}

	@Test
	void shouldConstructZeroAmount() {
		Money money = Money.of(BigDecimal.ZERO);
		assertEquals(new BigDecimal("0.00"), money.amount());
		assertTrue(money.isZero());
	}

	@Test
	void shouldConstructFromWholeRupees() {
		Money money = Money.ofRupees(250);
		assertEquals(new BigDecimal("250.00"), money.amount());
	}

	@Test
	void zeroFactoryReturnsZero() {
		assertEquals(new BigDecimal("0.00"), Money.zero().amount());
	}

	// --- Rejection ----------------------------------------------------------

	@Test
	void shouldRejectNullAmount() {
		assertThrows(IllegalArgumentException.class, () -> Money.of(null));
	}

	@Test
	void shouldRejectNegativeAmount() {
		assertThrows(IllegalArgumentException.class, () -> Money.of(new BigDecimal("-0.01")));
	}

	// --- Normalization ------------------------------------------------------

	@Test
	void shouldNormalizeExactlyRepresentableAmounts() {
		assertEquals(new BigDecimal("100.00"), Money.of(new BigDecimal("100")).amount());
		assertEquals(new BigDecimal("100.50"), Money.of(new BigDecimal("100.5")).amount());
		assertEquals(new BigDecimal("100.12"), Money.of(new BigDecimal("100.12")).amount());
	}

	@Test
	void normalizedAmountsHaveScaleTwo() {
		assertEquals(2, Money.of(new BigDecimal("7.1")).amount().scale());
	}

	@Test
	void shouldRejectAmountsRequiringRounding() {
		assertThrows(IllegalArgumentException.class, () -> Money.of(new BigDecimal("100.123")));
		assertThrows(IllegalArgumentException.class, () -> Money.of(new BigDecimal("10.145")));
		assertThrows(IllegalArgumentException.class, () -> Money.of(new BigDecimal("0.001")));
	}

	// --- Value equality & hash code ----------------------------------------

	@Test
	void shouldBeEqualForSameNormalizedAmount() {
		Money a = Money.of(new BigDecimal("10.5"));
		Money b = Money.of(new BigDecimal("10.50"));
		assertEquals(a, b);
		assertEquals(a.hashCode(), b.hashCode());
	}

	@Test
	void shouldNotBeEqualForDifferentAmounts() {
		Money a = Money.of(new BigDecimal("10.50"));
		Money b = Money.of(new BigDecimal("10.51"));
		assertNotEquals(a, b);
		assertNotEquals(a, Money.zero());
	}

	// --- Operations ---------------------------------------------------------

	@Test
	void shouldAddTwoAmounts() {
		Money sum = Money.of(new BigDecimal("10.25")).add(Money.of(new BigDecimal("5.50")));
		assertEquals(new BigDecimal("15.75"), sum.amount());
	}

	@Test
	void shouldRejectAddingNull() {
		Money money = Money.of(new BigDecimal("10.00"));
		assertThrows(IllegalArgumentException.class, () -> money.add(null));
	}

	@Test
	void shouldCompareAmounts() {
		Money small = Money.of(new BigDecimal("10.00"));
		Money large = Money.of(new BigDecimal("20.00"));

		assertTrue(small.isLessThan(large));
		assertTrue(large.isGreaterThan(small));
		assertEquals(0, small.compareTo(Money.of(new BigDecimal("10.0"))));
		assertFalse(small.isGreaterThan(large));
	}

	@Test
	void shouldRejectCompareAgainstNull() {
		assertThrows(IllegalArgumentException.class, () -> Money.of(BigDecimal.ONE).compareTo(null));
	}

	// --- Multiplication -----------------------------------------------------

	@Test
	void shouldMultiplyByPositiveQuantity() {
		Money result = Money.of(new BigDecimal("10.50")).multiply(3);
		assertEquals(new BigDecimal("31.50"), result.amount());
	}

	@Test
	void shouldMultiplyByZeroAndReturnZero() {
		Money result = Money.of(new BigDecimal("10.50")).multiply(0);
		assertEquals(Money.zero(), result);
		assertTrue(result.isZero());
		assertEquals(new BigDecimal("0.00"), result.amount());
	}

	@Test
	void shouldRejectNegativeQuantity() {
		Money money = Money.of(new BigDecimal("10.00"));
		assertThrows(IllegalArgumentException.class, () -> money.multiply(-1));
	}
}
