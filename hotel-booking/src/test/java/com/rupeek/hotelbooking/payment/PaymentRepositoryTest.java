package com.rupeek.hotelbooking.payment;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;

import com.rupeek.hotelbooking.common.persistence.JpaAuditingConfig;
import com.rupeek.hotelbooking.domain.common.Money;
import com.rupeek.hotelbooking.domain.common.PaymentMethod;

@DataJpaTest
@Import(JpaAuditingConfig.class)
class PaymentRepositoryTest {

	private static final UUID BOOKING_ID = UUID.fromString("55555555-5555-5555-5555-555555555555");

	@Autowired
	private PaymentRepository paymentRepository;

	private Payment paymentFor(UUID bookingId) {
		return new Payment(bookingId, Money.of(new BigDecimal("6000.00")), PaymentMethod.CARD);
	}

	@Test
	void shouldRejectASecondPaymentForTheSameBookingAtTheDatabaseLevel() {
		paymentRepository.saveAndFlush(paymentFor(BOOKING_ID));

		assertThrows(DataIntegrityViolationException.class,
				() -> paymentRepository.saveAndFlush(paymentFor(BOOKING_ID)));
	}

	@Test
	void shouldAllowOnePaymentPerBookingAndReportExistingPayments() {
		paymentRepository.saveAndFlush(paymentFor(BOOKING_ID));

		assertTrue(paymentRepository.existsByBookingId(BOOKING_ID));
		assertFalse(paymentRepository.existsByBookingId(UUID.fromString("66666666-6666-6666-6666-666666666666")));
	}
}
