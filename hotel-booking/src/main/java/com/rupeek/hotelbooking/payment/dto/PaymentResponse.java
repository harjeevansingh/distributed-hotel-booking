package com.rupeek.hotelbooking.payment.dto;

import java.util.UUID;

import com.rupeek.hotelbooking.domain.common.Money;
import com.rupeek.hotelbooking.domain.common.PaymentMethod;
import com.rupeek.hotelbooking.domain.common.PaymentStatus;
import com.rupeek.hotelbooking.payment.Payment;

public record PaymentResponse(
		UUID id,
		UUID bookingId,
		Money amount,
		PaymentMethod method,
		PaymentStatus status,
		String gatewayReference) {

	public static PaymentResponse from(Payment payment) {
		return new PaymentResponse(payment.getId(), payment.getBookingId(), payment.getAmount(), payment.getMethod(),
				payment.getStatus(), payment.getGatewayReference());
	}
}
