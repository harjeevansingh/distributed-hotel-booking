package com.rupeek.hotelbooking.payment;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {

	boolean existsByBookingId(UUID bookingId);

	Optional<Payment> findByBookingId(UUID bookingId);
}
