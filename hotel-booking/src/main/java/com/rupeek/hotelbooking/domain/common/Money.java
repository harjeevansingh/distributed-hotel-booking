package com.rupeek.hotelbooking.domain.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Immutable value object representing a monetary amount.
 *
 * <p>INR is the only supported currency for this assignment, so no currency
 * field is modelled; {@code double} and {@code float} are never used.
 *
 * <p>{@code Money} represents a valid monetary amount and never silently rounds:
 * an amount that cannot be represented exactly at two decimal places is rejected
 * rather than rounded. Rounding is a business-calculation concern and must be
 * applied explicitly at the calculation boundary before constructing a
 * {@code Money}.
 */
public record Money(BigDecimal amount) implements Comparable<Money> {

	private static final int SCALE = 2;
	private static final RoundingMode ROUNDING_MODE = RoundingMode.UNNECESSARY;

	/**
	 * Rejects amounts that cannot be represented exactly at scale 2 rather than
	 * rounding them.
	 *
	 * @throws IllegalArgumentException if {@code amount} is null, negative or requires rounding
	 */
	public Money {
		if (amount == null) {
			throw new IllegalArgumentException("Money amount must not be null");
		}
		if (amount.signum() < 0) {
			throw new IllegalArgumentException("Money amount must not be negative: " + amount);
		}
		try {
			amount = amount.setScale(SCALE, ROUNDING_MODE);
		} catch (ArithmeticException ex) {
			throw new IllegalArgumentException(
					"Money amount must not require rounding to " + SCALE + " decimal places: " + amount, ex);
		}
	}

	public static Money of(BigDecimal amount) {
		return new Money(amount);
	}

	public static Money ofRupees(long rupees) {
		return new Money(BigDecimal.valueOf(rupees));
	}

	public static Money zero() {
		return new Money(BigDecimal.ZERO);
	}

	public Money add(Money other) {
		if (other == null) {
			throw new IllegalArgumentException("Cannot add a null Money");
		}
		return new Money(this.amount.add(other.amount));
	}

	/**
	 * Multiplication by an integer preserves the scale exactly, so the result never
	 * requires rounding.
	 *
	 * @throws IllegalArgumentException if {@code quantity} is negative
	 */
	public Money multiply(int quantity) {
		if (quantity < 0) {
			throw new IllegalArgumentException("Quantity must not be negative: " + quantity);
		}
		return new Money(this.amount.multiply(BigDecimal.valueOf(quantity)));
	}

	public boolean isZero() {
		return amount.signum() == 0;
	}

	public boolean isGreaterThan(Money other) {
		return compareTo(other) > 0;
	}

	public boolean isLessThan(Money other) {
		return compareTo(other) < 0;
	}

	@Override
	public int compareTo(Money other) {
		if (other == null) {
			throw new IllegalArgumentException("Cannot compare against a null Money");
		}
		return this.amount.compareTo(other.amount);
	}
}
