package com.rupeek.hotelbooking.cancellation.refund;

/** Outcome of a refund attempt; the reference is present only on success. */
public record RefundResult(boolean successful, String reference) {

	public static RefundResult success(String reference) {
		return new RefundResult(true, reference);
	}

	public static RefundResult failure() {
		return new RefundResult(false, null);
	}
}
