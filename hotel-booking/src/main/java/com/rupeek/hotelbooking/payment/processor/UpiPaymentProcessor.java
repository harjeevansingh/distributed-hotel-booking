package com.rupeek.hotelbooking.payment.processor;

import java.util.UUID;

import org.springframework.stereotype.Component;

import com.rupeek.hotelbooking.domain.common.Money;
import com.rupeek.hotelbooking.domain.common.PaymentMethod;

@Component
public class UpiPaymentProcessor implements PaymentProcessor {

	@Override
	public PaymentMethod method() {
		return PaymentMethod.UPI;
	}

	@Override
	public PaymentResult process(UUID bookingId, Money amount) {
		return PaymentResult.success("UPI-" + bookingId);
	}
}
