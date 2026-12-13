package com.rupeek.hotelbooking.roomtype;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

import com.rupeek.hotelbooking.common.persistence.AuditableEntity;
import com.rupeek.hotelbooking.domain.common.Amenity;
import com.rupeek.hotelbooking.domain.common.Money;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;

/** Referenced by a plain {@code propertyId} UUID rather than a JPA association. */
@Entity
@Table(name = "room_types")
@Getter
public class RoomType extends AuditableEntity {

	private static final int MAX_NAME_LENGTH = 150;
	private static final int MAX_DESCRIPTION_LENGTH = 2000;

	@Column(name = "property_id", nullable = false)
	private UUID propertyId;

	@NotBlank
	@Size(max = MAX_NAME_LENGTH)
	@Column(nullable = false, length = MAX_NAME_LENGTH)
	private String name;

	@Size(max = MAX_DESCRIPTION_LENGTH)
	@Column(length = MAX_DESCRIPTION_LENGTH)
	private String description;

	@Column(name = "total_rooms", nullable = false)
	private int totalRooms;

	@Column(name = "max_occupancy", nullable = false)
	private int maxOccupancy;

	@Embedded
	@AttributeOverride(name = "amount",
			column = @Column(name = "price_per_night", nullable = false, precision = 19, scale = 2))
	private Money pricePerNight;

	@ElementCollection(fetch = FetchType.LAZY)
	@CollectionTable(name = "room_type_amenities", joinColumns = @JoinColumn(name = "room_type_id"))
	@Enumerated(EnumType.STRING)
	@Column(name = "amenity", nullable = false, length = 50)
	private Set<Amenity> amenities;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private RoomTypeStatus status;

	protected RoomType() {
	}

	public RoomType(UUID propertyId, String name, String description, int totalRooms, int maxOccupancy,
			Money pricePerNight, Set<Amenity> amenities) {
		this(propertyId, name, description, totalRooms, maxOccupancy, pricePerNight, amenities,
				RoomTypeStatus.ACTIVE);
	}

	public RoomType(UUID propertyId, String name, String description, int totalRooms, int maxOccupancy,
			Money pricePerNight, Set<Amenity> amenities, RoomTypeStatus status) {
		if (propertyId == null) {
			throw new IllegalArgumentException("propertyId must not be null");
		}
		if (status == null) {
			throw new IllegalArgumentException("status must not be null");
		}
		if (totalRooms <= 0) {
			throw new IllegalArgumentException("totalRooms must be greater than zero");
		}
		if (maxOccupancy <= 0) {
			throw new IllegalArgumentException("maxOccupancy must be greater than zero");
		}
		if (pricePerNight == null) {
			throw new IllegalArgumentException("pricePerNight must not be null");
		}
		if (pricePerNight.isZero()) {
			throw new IllegalArgumentException("pricePerNight must be greater than zero");
		}
		String validatedName = requireValidName(name);
		String validatedDescription = requireValidDescription(description);
		Set<Amenity> validatedAmenities = immutableAmenities(amenities);

		this.propertyId = propertyId;
		this.name = validatedName;
		this.description = validatedDescription;
		this.totalRooms = totalRooms;
		this.maxOccupancy = maxOccupancy;
		this.pricePerNight = pricePerNight;
		this.amenities = validatedAmenities;
		this.status = status;
	}

	/**
	 * {@code propertyId} and {@code status} are not editable here.
	 *
	 * <p>{@code totalRooms} is the maximum number of sellable rooms per night and
	 * may be reduced below existing booking commitments: existing bookings remain
	 * valid and availability logic prevents further bookings beyond the new limit.
	 */
	public void update(String name, String description, int totalRooms, int maxOccupancy, Money pricePerNight,
			Set<Amenity> amenities) {
		if (totalRooms <= 0) {
			throw new IllegalArgumentException("totalRooms must be greater than zero");
		}
		if (maxOccupancy <= 0) {
			throw new IllegalArgumentException("maxOccupancy must be greater than zero");
		}
		if (pricePerNight == null) {
			throw new IllegalArgumentException("pricePerNight must not be null");
		}
		if (pricePerNight.isZero()) {
			throw new IllegalArgumentException("pricePerNight must be greater than zero");
		}
		String validatedName = requireValidName(name);
		String validatedDescription = requireValidDescription(description);
		Set<Amenity> validatedAmenities = immutableAmenities(amenities);

		this.name = validatedName;
		this.description = validatedDescription;
		this.totalRooms = totalRooms;
		this.maxOccupancy = maxOccupancy;
		this.pricePerNight = pricePerNight;
		this.amenities = validatedAmenities;
	}

	/** Idempotent: activating an active room type is a no-op. */
	public void activate() {
		this.status = RoomTypeStatus.ACTIVE;
	}

	/** Idempotent: deactivating an inactive room type is a no-op. */
	public void deactivate() {
		this.status = RoomTypeStatus.INACTIVE;
	}

	private static String requireValidName(String name) {
		if (name == null || name.isBlank()) {
			throw new IllegalArgumentException("name must not be null or blank");
		}
		String stripped = name.strip();
		if (stripped.length() > MAX_NAME_LENGTH) {
			throw new IllegalArgumentException("name must not exceed " + MAX_NAME_LENGTH + " characters");
		}
		return stripped;
	}

	private static String requireValidDescription(String description) {
		if (description != null && description.length() > MAX_DESCRIPTION_LENGTH) {
			throw new IllegalArgumentException(
					"description must not exceed " + MAX_DESCRIPTION_LENGTH + " characters");
		}
		return description;
	}

	private static Set<Amenity> immutableAmenities(Set<Amenity> amenities) {
		if (amenities == null || amenities.isEmpty()) {
			return Collections.emptySet();
		}
		return Collections.unmodifiableSet(EnumSet.copyOf(amenities));
	}
}
