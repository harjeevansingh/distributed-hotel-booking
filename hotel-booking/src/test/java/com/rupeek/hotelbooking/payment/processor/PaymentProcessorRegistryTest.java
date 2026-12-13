package com.rupeek.hotelbooking.payment.processor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.rupeek.hotelbooking.domain.common.Money;
import com.rupeek.hotelbooking.domain.common.PaymentMethod;

class PaymentProcessorRegistryTest {

	private static final UUID BOOKING_ID = UUID.fromString("55555555-5555-5555-5555-555555555555");

	@Test
	void shouldResolveEachMethodToItsOwnProcessor() {
		PaymentProcessorRegistry registry = new PaymentProcessorRegistry(
				List.of(new CardPaymentProcessor(), new UpiPaymentProcessor(), new WalletPaymentProcessor()));

		assertInstanceOf(CardPaymentProcessor.class, registry.resolve(PaymentMethod.CARD));
		assertInstanceOf(UpiPaymentProcessor.class, registry.resolve(PaymentMethod.UPI));
		assertInstanceOf(WalletPaymentProcessor.class, registry.resolve(PaymentMethod.WALLET));
	}

	@Test
	void shouldRejectAMethodWithoutAProcessor() {
		PaymentProcessorRegistry registry = new PaymentProcessorRegistry(List.of());

		assertThrows(IllegalArgumentException.class, () -> registry.resolve(PaymentMethod.CARD));
	}

	@Test
	void everyProcessorSucceedsDeterministicallyWithItsOwnReference() {
		Money amount = Money.of(new BigDecimal("1000.00"));

		PaymentResult card = new CardPaymentProcessor().process(BOOKING_ID, amount);
		PaymentResult upi = new UpiPaymentProcessor().process(BOOKING_ID, amount);
		PaymentResult wallet = new WalletPaymentProcessor().process(BOOKING_ID, amount);

		assertTrue(card.successful());
		assertTrue(upi.successful());
		assertTrue(wallet.successful());
		assertEquals("CARD-" + BOOKING_ID, card.gatewayReference());
		assertEquals("UPI-" + BOOKING_ID, upi.gatewayReference());
		assertEquals("WALLET-" + BOOKING_ID, wallet.gatewayReference());
	}
}
