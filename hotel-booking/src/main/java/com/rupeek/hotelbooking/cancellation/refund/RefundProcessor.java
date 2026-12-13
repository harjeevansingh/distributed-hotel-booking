package com.rupeek.hotelbooking.cancellation.refund;

import com.rupeek.hotelbooking.domain.common.Money;
import com.rupeek.hotelbooking.payment.Payment;

/** Synchronous, mocked stand-in for an external refund gateway. */
public interface RefundProcessor {

	RefundResult refund(Payment payment, Money amount);
}
