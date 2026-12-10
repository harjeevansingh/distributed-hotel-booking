package com.rupeek.hotelbooking.domain.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Immutable value object representing a monetary amount.
 *
 * <p>INR is the only supported currency for this assignment, so no currency
 * field is modelled. Two-decimal precision is enforced at construction time;
 * {@code double} and {@code float} are never used, so all maths goes through
 * {@link BigDecimal}.
 *
 * <p>As a record this type gets value-based {@code equals}, {@code hashCode}
 * and {@code toString} for free from its single {@code amount} component.
 */
public record Money(BigDecimal amount) implements Comparable<Money> {

	private static final int SCALE = 2;
	private static final RoundingMode ROUNDING_MODE = RoundingMode.HALF_UP;

	/**
	 * Compact canonical constructor: rejects invalid amounts and normalizes the
	 * value to exactly two decimal places.
	 */
	public Money {
		if (amount == null) {
			throw new IllegalArgumentException("Money amount must not be null");
		}
		if (amount.signum() < 0) {
			throw new IllegalArgumentException("Money amount must not be negative: " + amount);
		}
		amount = amount.setScale(SCALE, ROUNDING_MODE);
	}

	/** Factory method for a {@link BigDecimal} amount. */
	public static Money of(BigDecimal amount) {
		return new Money(amount);
	}

	/** Factory method for a whole number of rupees. */
	public static Money ofRupees(long rupees) {
		return new Money(BigDecimal.valueOf(rupees));
	}

	/** The additive identity, {@code ₹0.00}. */
	public static Money zero() {
		return new Money(BigDecimal.ZERO);
	}

	/**
	 * Returns the sum of this amount and {@code other} as a new {@code Money}.
	 * The result is re-validated and re-normalized by the canonical constructor.
	 */
	public Money add(Money other) {
		if (other == null) {
			throw new IllegalArgumentException("Cannot add a null Money");
		}
		return new Money(this.amount.add(other.amount));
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
