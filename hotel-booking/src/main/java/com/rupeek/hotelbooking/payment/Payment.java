package com.rupeek.hotelbooking.payment;

import java.util.UUID;

import com.rupeek.hotelbooking.common.persistence.AuditableEntity;
import com.rupeek.hotelbooking.domain.common.Money;
import com.rupeek.hotelbooking.domain.common.PaymentMethod;
import com.rupeek.hotelbooking.domain.common.PaymentStatus;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;

@Entity
@Table(name = "payments",
		uniqueConstraints = @UniqueConstraint(name = "uk_payments_booking", columnNames = "booking_id"))
@Getter
public class Payment extends AuditableEntity {

	@Column(name = "booking_id", nullable = false)
	private UUID bookingId;

	@Embedded
	@AttributeOverride(name = "amount", column = @Column(name = "amount", nullable = false, precision = 19, scale = 2))
	private Money amount;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private PaymentMethod method;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private PaymentStatus status;

	@Column(name = "gateway_reference", length = 100)
	private String gatewayReference;

	@Embedded
	@AttributeOverride(name = "amount",
			column = @Column(name = "refunded_amount", precision = 19, scale = 2))
	private Money refundedAmount;

	@Column(name = "refund_reference", length = 100)
	private String refundReference;

	protected Payment() {
	}

	public Payment(UUID bookingId, Money amount, PaymentMethod method) {
		if (bookingId == null) {
			throw new IllegalArgumentException("bookingId must not be null");
		}
		if (amount == null) {
			throw new IllegalArgumentException("amount must not be null");
		}
		if (method == null) {
			throw new IllegalArgumentException("method must not be null");
		}

		this.bookingId = bookingId;
		this.amount = amount;
		this.method = method;
		this.status = PaymentStatus.INITIATED;
	}

	/** Settles the payment positively, recording the gateway's reference. */
	public void markSucceeded(String gatewayReference) {
		if (status != PaymentStatus.INITIATED) {
			throw new IllegalStateException("Payment cannot succeed from status " + status);
		}
		this.status = PaymentStatus.SUCCESS;
		this.gatewayReference = gatewayReference;
	}

	/** Terminal: a failed payment stays failed. Retrying needs a new booking. */
	public void markFailed() {
		if (status != PaymentStatus.INITIATED) {
			throw new IllegalStateException("Payment cannot fail from status " + status);
		}
		this.status = PaymentStatus.FAILED;
	}

	/**
	 * Records a completed refund. Only a settled payment can be refunded, at most
	 * once, and never for more than was taken; the payment status itself is unchanged.
	 */
	public void recordRefund(Money amount, String reference) {
		if (status != PaymentStatus.SUCCESS) {
			throw new IllegalStateException("Payment cannot be refunded from status " + status);
		}
		if (amount == null || amount.isZero()) {
			throw new IllegalArgumentException("refunded amount must be greater than zero");
		}
		if (amount.isGreaterThan(this.amount)) {
			throw new IllegalArgumentException("refunded amount must not exceed the paid amount: " + this.amount);
		}
		if (refundedAmount != null) {
			throw new IllegalStateException("Payment has already been refunded: " + refundedAmount);
		}

		this.refundedAmount = amount;
		this.refundReference = reference;
	}
}
