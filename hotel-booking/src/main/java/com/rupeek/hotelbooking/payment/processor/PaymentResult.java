package com.rupeek.hotelbooking.payment.processor;

/** Outcome of a payment attempt; the gateway reference is present only on success. */
public record PaymentResult(boolean successful, String gatewayReference) {

	public static PaymentResult success(String gatewayReference) {
		return new PaymentResult(true, gatewayReference);
	}

	public static PaymentResult failure() {
		return new PaymentResult(false, null);
	}
}
