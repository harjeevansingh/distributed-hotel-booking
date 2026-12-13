package com.rupeek.hotelbooking.payment.dto;

import java.util.UUID;

import com.rupeek.hotelbooking.domain.common.PaymentMethod;

import jakarta.validation.constraints.NotNull;

public record CreatePaymentRequest(
		@NotNull UUID bookingId,
		@NotNull PaymentMethod paymentMethod) {
}
