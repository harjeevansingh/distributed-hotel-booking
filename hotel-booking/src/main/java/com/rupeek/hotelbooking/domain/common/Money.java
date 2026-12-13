package com.rupeek.hotelbooking.domain.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * INR-only monetary value ({@code double}/{@code float} are never used).
 *
 * <p>Never silently rounds: an amount that cannot be represented exactly at two
 * decimal places is rejected. Callers round explicitly before constructing a
 * {@code Money}.
 */
public record Money(BigDecimal amount) implements Comparable<Money> {

	private static final int SCALE = 2;
	private static final RoundingMode ROUNDING_MODE = RoundingMode.UNNECESSARY;

	/** Rejects amounts that cannot be represented exactly at scale 2. */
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

	/** Integer multiplication preserves scale, so the result never needs rounding. */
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
