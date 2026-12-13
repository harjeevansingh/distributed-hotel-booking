package com.rupeek.hotelbooking.cancellation;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.rupeek.hotelbooking.booking.Booking;
import com.rupeek.hotelbooking.booking.BookingRepository;
import com.rupeek.hotelbooking.booking.exception.BookingNotFoundException;
import com.rupeek.hotelbooking.cancellation.dto.CancellationResponse;
import com.rupeek.hotelbooking.cancellation.policy.CancellationPolicy;
import com.rupeek.hotelbooking.cancellation.refund.RefundProcessor;
import com.rupeek.hotelbooking.cancellation.refund.RefundResult;
import com.rupeek.hotelbooking.domain.common.BookingStatus;
import com.rupeek.hotelbooking.domain.common.Money;
import com.rupeek.hotelbooking.payment.Payment;
import com.rupeek.hotelbooking.payment.PaymentRepository;

@Service
public class CancellationService {

	private final BookingRepository bookingRepository;
	private final PaymentRepository paymentRepository;
	private final CancellationPolicy cancellationPolicy;
	private final RefundProcessor refundProcessor;

	public CancellationService(BookingRepository bookingRepository, PaymentRepository paymentRepository,
			CancellationPolicy cancellationPolicy, RefundProcessor refundProcessor) {
		this.bookingRepository = bookingRepository;
		this.paymentRepository = paymentRepository;
		this.cancellationPolicy = cancellationPolicy;
		this.refundProcessor = refundProcessor;
	}

	/**
	 * Cancels a booking and refunds what the policy allows.
	 *
	 * <p>The booking row is locked for the whole transaction, so a concurrent
	 * payment or cancellation for the same booking waits and then sees the settled
	 * state. A confirmed booking is only cancelled once its refund has succeeded —
	 * a failed refund leaves the booking confirmed.
	 */
	@Transactional
	public CancellationResponse cancelBooking(UUID bookingId) {
		Booking booking = bookingRepository.findByIdForUpdate(bookingId)
				.orElseThrow(() -> new BookingNotFoundException(bookingId));

		// Only a confirmed booking has money to refund, so only then is a payment read.
		Payment payment = booking.getStatus() == BookingStatus.CONFIRMED ? findPayment(booking) : null;
		Money paidAmount = payment == null ? Money.zero() : payment.getAmount();

		Money refundAmount = cancellationPolicy.refundFor(booking, paidAmount);
		String refundReference = null;

		if (refundAmount.isGreaterThan(Money.zero())) {
			RefundResult result = refundProcessor.refund(payment, refundAmount);
			if (!result.successful()) {
				throw new IllegalStateException("Refund failed for booking: " + booking.getId());
			}
			payment.recordRefund(refundAmount, result.reference());
			paymentRepository.save(payment);
			refundReference = result.reference();
		}

		booking.cancel();
		bookingRepository.save(booking);
		return new CancellationResponse(booking.getId(), booking.getStatus(), refundAmount, refundReference);
	}

	private Payment findPayment(Booking booking) {
		return paymentRepository.findByBookingId(booking.getId())
				.orElseThrow(() -> new IllegalStateException("No payment found for confirmed booking: " + booking.getId()));
	}
}
