package com.rupeek.hotelbooking.cancellation.refund;

import org.springframework.stereotype.Component;

import com.rupeek.hotelbooking.domain.common.Money;
import com.rupeek.hotelbooking.payment.Payment;

@Component
public class MockRefundProcessor implements RefundProcessor {

	@Override
	public RefundResult refund(Payment payment, Money amount) {
		return RefundResult.success("REFUND-" + payment.getBookingId());
	}
}
