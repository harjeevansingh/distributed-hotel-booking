package com.rupeek.hotelbooking.payment.processor;

import java.util.UUID;

import org.springframework.stereotype.Component;

import com.rupeek.hotelbooking.domain.common.Money;
import com.rupeek.hotelbooking.domain.common.PaymentMethod;

@Component
public class WalletPaymentProcessor implements PaymentProcessor {

	@Override
	public PaymentMethod method() {
		return PaymentMethod.WALLET;
	}

	@Override
	public PaymentResult process(UUID bookingId, Money amount) {
		return PaymentResult.success("WALLET-" + bookingId);
	}
}
