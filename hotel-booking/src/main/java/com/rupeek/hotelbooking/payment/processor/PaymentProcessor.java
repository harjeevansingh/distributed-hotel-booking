package com.rupeek.hotelbooking.payment.processor;

import java.util.UUID;

import com.rupeek.hotelbooking.domain.common.Money;
import com.rupeek.hotelbooking.domain.common.PaymentMethod;

/** Synchronous, mocked stand-in for an external payment gateway. */
public interface PaymentProcessor {

	PaymentMethod method();

	PaymentResult process(UUID bookingId, Money amount);
}
