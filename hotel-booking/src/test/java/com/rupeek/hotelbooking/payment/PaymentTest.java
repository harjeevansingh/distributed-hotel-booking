package com.rupeek.hotelbooking.payment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.rupeek.hotelbooking.domain.common.Money;
import com.rupeek.hotelbooking.domain.common.PaymentMethod;
import com.rupeek.hotelbooking.domain.common.PaymentStatus;

class PaymentTest {

	private static final UUID BOOKING_ID = UUID.fromString("55555555-5555-5555-5555-555555555555");

	private static Money money(String value) {
		return Money.of(new BigDecimal(value));
	}

	private static Payment payment(String paidAmount) {
		return new Payment(BOOKING_ID, money(paidAmount), PaymentMethod.CARD);
	}

	private static Payment successfulPayment(String paidAmount) {
		Payment payment = payment(paidAmount);
		payment.markSucceeded("CARD-ref");
		return payment;
	}

	@Test
	void successfulPaymentAcceptsARefund() {
		Payment payment = successfulPayment("6000.00");

		payment.recordRefund(money("1500.00"), "REFUND-1");

		assertEquals(money("1500.00"), payment.getRefundedAmount());
		assertEquals("REFUND-1", payment.getRefundReference());
		// Refunding never changes the payment's own status.
		assertEquals(PaymentStatus.SUCCESS, payment.getStatus());
	}

	@Test
	void refundingTheWholePaidAmountIsAllowed() {
		Payment payment = successfulPayment("6000.00");

		payment.recordRefund(money("6000.00"), "REFUND-1");

		assertEquals(money("6000.00"), payment.getRefundedAmount());
	}

	@Test
	void initiatedPaymentRejectsARefund() {
		Payment payment = payment("6000.00");

		assertThrows(IllegalStateException.class, () -> payment.recordRefund(money("1500.00"), "REFUND-1"));
	}

	@Test
	void failedPaymentRejectsARefund() {
		Payment payment = payment("6000.00");
		payment.markFailed();

		assertThrows(IllegalStateException.class, () -> payment.recordRefund(money("1500.00"), "REFUND-1"));
	}

	@Test
	void nullRefundAmountIsRejected() {
		Payment payment = successfulPayment("6000.00");

		assertThrows(IllegalArgumentException.class, () -> payment.recordRefund(null, "REFUND-1"));
	}

	@Test
	void zeroRefundAmountIsRejected() {
		Payment payment = successfulPayment("6000.00");

		assertThrows(IllegalArgumentException.class, () -> payment.recordRefund(money("0.00"), "REFUND-1"));
	}

	@Test
	void refundLargerThanThePaidAmountIsRejected() {
		Payment payment = successfulPayment("6000.00");

		assertThrows(IllegalArgumentException.class, () -> payment.recordRefund(money("6000.01"), "REFUND-1"));
	}

	@Test
	void secondRefundIsRejectedWithoutOverwritingTheFirst() {
		Payment payment = successfulPayment("6000.00");
		payment.recordRefund(money("1500.00"), "REFUND-1");

		assertThrows(IllegalStateException.class, () -> payment.recordRefund(money("2000.00"), "REFUND-2"));

		assertEquals(money("1500.00"), payment.getRefundedAmount());
		assertEquals("REFUND-1", payment.getRefundReference());
	}
}
