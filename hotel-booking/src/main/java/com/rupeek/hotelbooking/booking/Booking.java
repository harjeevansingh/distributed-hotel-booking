package com.rupeek.hotelbooking.booking;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import com.rupeek.hotelbooking.common.persistence.AuditableEntity;
import com.rupeek.hotelbooking.domain.common.BookingStatus;
import com.rupeek.hotelbooking.domain.common.Money;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;

@Entity
@Table(name = "bookings")
@Getter
public class Booking extends AuditableEntity {

	@Column(name = "room_type_id", nullable = false)
	private UUID roomTypeId;

	@Column(name = "check_in_date", nullable = false)
	private LocalDate checkInDate;

	@Column(name = "check_out_date", nullable = false)
	private LocalDate checkOutDate;

	@Column(name = "number_of_rooms", nullable = false)
	private int numberOfRooms;

	@Column(name = "number_of_guests", nullable = false)
	private int numberOfGuests;

	@Embedded
	@AttributeOverride(name = "amount",
			column = @Column(name = "price_per_night", nullable = false, precision = 19, scale = 2))
	private Money pricePerNight;

	@Embedded
	@AttributeOverride(name = "amount",
			column = @Column(name = "total_amount", nullable = false, precision = 19, scale = 2))
	private Money totalAmount;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private BookingStatus status;

	protected Booking() {
	}

	public Booking(UUID roomTypeId, LocalDate checkInDate, LocalDate checkOutDate, int numberOfRooms,
			int numberOfGuests, Money pricePerNight) {
		if (roomTypeId == null) {
			throw new IllegalArgumentException("roomTypeId must not be null");
		}
		requireValidStay(checkInDate, checkOutDate);
		if (numberOfRooms <= 0) {
			throw new IllegalArgumentException("numberOfRooms must be greater than zero");
		}
		if (numberOfGuests <= 0) {
			throw new IllegalArgumentException("numberOfGuests must be greater than zero");
		}
		if (pricePerNight == null) {
			throw new IllegalArgumentException("pricePerNight must not be null");
		}

		this.roomTypeId = roomTypeId;
		this.checkInDate = checkInDate;
		this.checkOutDate = checkOutDate;
		this.numberOfRooms = numberOfRooms;
		this.numberOfGuests = numberOfGuests;
		this.pricePerNight = pricePerNight;
		// Check-out is exclusive, so the nights billed are the days between the dates.
		this.totalAmount = pricePerNight.multiply(numberOfRooms)
				.multiply((int) ChronoUnit.DAYS.between(checkInDate, checkOutDate));
		this.status = BookingStatus.PENDING_PAYMENT;
	}

	/**
	 * The stay's date rule, shared with the booking flow so an invalid range is
	 * rejected before any inventory work — the rule itself lives in only one place.
	 */
	static void requireValidStay(LocalDate checkInDate, LocalDate checkOutDate) {
		if (checkInDate == null || checkOutDate == null) {
			throw new IllegalArgumentException("check-in and check-out dates must not be null");
		}
		if (!checkInDate.isBefore(checkOutDate)) {
			throw new IllegalArgumentException("check-in date must be before check-out date");
		}
	}

	/** Confirmable only while awaiting payment. */
	public void confirm() {
		if (status != BookingStatus.PENDING_PAYMENT) {
			throw new IllegalStateException("Booking cannot be confirmed from status " + status);
		}
		this.status = BookingStatus.CONFIRMED;
	}

	/** A payment failure is only meaningful while awaiting payment. */
	public void markPaymentFailed() {
		if (status != BookingStatus.PENDING_PAYMENT) {
			throw new IllegalStateException("Booking cannot fail payment from status " + status);
		}
		this.status = BookingStatus.PAYMENT_FAILED;
	}

	/** Cancellable before payment or once confirmed, but not from a terminal state. */
	public void cancel() {
		if (status != BookingStatus.PENDING_PAYMENT && status != BookingStatus.CONFIRMED) {
			throw new IllegalStateException("Booking cannot be cancelled from status " + status);
		}
		this.status = BookingStatus.CANCELLED;
	}
}
