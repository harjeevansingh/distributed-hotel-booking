package com.rupeek.hotelbooking.payment;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.rupeek.hotelbooking.booking.Booking;
import com.rupeek.hotelbooking.booking.BookingRepository;
import com.rupeek.hotelbooking.booking.exception.BookingNotFoundException;
import com.rupeek.hotelbooking.domain.common.BookingStatus;
import com.rupeek.hotelbooking.payment.dto.CreatePaymentRequest;
import com.rupeek.hotelbooking.payment.processor.PaymentProcessor;
import com.rupeek.hotelbooking.payment.processor.PaymentProcessorRegistry;
import com.rupeek.hotelbooking.payment.processor.PaymentResult;

@Service
public class PaymentService {

	private final BookingRepository bookingRepository;
	private final PaymentRepository paymentRepository;
	private final PaymentProcessorRegistry processorRegistry;

	public PaymentService(BookingRepository bookingRepository, PaymentRepository paymentRepository,
			PaymentProcessorRegistry processorRegistry) {
		this.bookingRepository = bookingRepository;
		this.paymentRepository = paymentRepository;
		this.processorRegistry = processorRegistry;
	}

	/**
	 * Pays for an existing booking. The amount is always the booking's own total —
	 * never anything supplied by the caller — and the booking is only ever moved by
	 * its own domain transitions, so a failed payment can never leave it confirmed.
	 *
	 * <p>The booking row is locked for the whole transaction, so a concurrent
	 * payment for the same booking waits and then finds it no longer pending —
	 * exactly one attempt reaches the processor.
	 *
	 * <p>A booking takes at most one payment (enforced here and by a unique
	 * constraint), and a failed payment is terminal: retrying needs a new booking.
	 */
	@Transactional
	public Payment processPayment(CreatePaymentRequest request) {
		Booking booking = bookingRepository.findByIdForUpdate(request.bookingId())
				.orElseThrow(() -> new BookingNotFoundException(request.bookingId()));
		if (booking.getStatus() != BookingStatus.PENDING_PAYMENT) {
			throw new IllegalStateException("Booking is not awaiting payment: " + booking.getId());
		}
		if (paymentRepository.existsByBookingId(booking.getId())) {
			throw new IllegalStateException("A payment already exists for booking: " + booking.getId());
		}

		Payment payment = new Payment(booking.getId(), booking.getTotalAmount(), request.paymentMethod());
		PaymentProcessor processor = processorRegistry.resolve(request.paymentMethod());
		PaymentResult result = processor.process(booking.getId(), payment.getAmount());

		if (result.successful()) {
			payment.markSucceeded(result.gatewayReference());
			booking.confirm();
		} else {
			payment.markFailed();
			booking.markPaymentFailed();
		}

		bookingRepository.save(booking);
		return paymentRepository.save(payment);
	}
}
