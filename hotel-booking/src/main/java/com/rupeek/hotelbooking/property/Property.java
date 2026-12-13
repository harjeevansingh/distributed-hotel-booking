package com.rupeek.hotelbooking.property;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

import com.rupeek.hotelbooking.common.persistence.AuditableEntity;
import com.rupeek.hotelbooking.domain.common.Amenity;
import com.rupeek.hotelbooking.domain.common.Location;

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

/**
 * A bookable property owned by an {@link com.rupeek.hotelbooking.owner.Owner}.
 *
 * <p>The owning owner is referenced by a plain {@code ownerId} UUID rather than a
 * JPA association, keeping the aggregate boundary explicit.
 */
@Entity
@Table(name = "properties")
@Getter
public class Property extends AuditableEntity {

	private static final int MAX_NAME_LENGTH = 150;
	private static final int MAX_DESCRIPTION_LENGTH = 2000;

	@Column(name = "owner_id", nullable = false)
	private UUID ownerId;

	@NotBlank
	@Size(max = MAX_NAME_LENGTH)
	@Column(nullable = false, length = MAX_NAME_LENGTH)
	private String name;

	@Size(max = MAX_DESCRIPTION_LENGTH)
	@Column(length = MAX_DESCRIPTION_LENGTH)
	private String description;

	/**
	 * {@link Location} is an immutable record with a validating canonical
	 * constructor and no no-arg constructor, so it is mapped as an embedded value
	 * object; Hibernate hydrates it through the record's canonical constructor.
	 */
	@Embedded
	private Location location;

	@ElementCollection(fetch = FetchType.LAZY)
	@CollectionTable(name = "property_amenities", joinColumns = @JoinColumn(name = "property_id"))
	@Enumerated(EnumType.STRING)
	@Column(name = "amenity", nullable = false, length = 50)
	private Set<Amenity> amenities;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private PropertyStatus status;

	protected Property() {
	}

	public Property(UUID ownerId, String name, String description, Location location, Set<Amenity> amenities) {
		this(ownerId, name, description, location, amenities, PropertyStatus.ACTIVE);
	}

	public Property(UUID ownerId, String name, String description, Location location, Set<Amenity> amenities,
			PropertyStatus status) {
		if (ownerId == null) {
			throw new IllegalArgumentException("ownerId must not be null");
		}
		if (status == null) {
			throw new IllegalArgumentException("status must not be null");
		}
		String validatedName = requireValidName(name);
		String validatedDescription = requireValidDescription(description);
		Location validatedLocation = requireValidLocation(location);
		Set<Amenity> validatedAmenities = immutableAmenities(amenities);

		this.ownerId = ownerId;
		this.name = validatedName;
		this.description = validatedDescription;
		this.location = validatedLocation;
		this.amenities = validatedAmenities;
		this.status = status;
	}

	/**
	 * Updates the editable fields of this property, validating and normalizing
	 * them exactly as the constructor does. {@code ownerId} and {@code status}
	 * are not editable through this method, so they — and the entity identity —
	 * are preserved.
	 */
	public void update(String name, String description, Location location, Set<Amenity> amenities) {
		String validatedName = requireValidName(name);
		String validatedDescription = requireValidDescription(description);
		Location validatedLocation = requireValidLocation(location);
		Set<Amenity> validatedAmenities = immutableAmenities(amenities);

		this.name = validatedName;
		this.description = validatedDescription;
		this.location = validatedLocation;
		this.amenities = validatedAmenities;
	}

	/** Idempotent: activating an already-active property is a no-op. */
	public void activate() {
		this.status = PropertyStatus.ACTIVE;
	}

	/** Idempotent: deactivating an already-inactive property is a no-op. */
	public void deactivate() {
		this.status = PropertyStatus.INACTIVE;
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

	private static Location requireValidLocation(Location location) {
		if (location == null) {
			throw new IllegalArgumentException("location must not be null");
		}
		return location;
	}

	private static Set<Amenity> immutableAmenities(Set<Amenity> amenities) {
		if (amenities == null || amenities.isEmpty()) {
			return Collections.emptySet();
		}
		return Collections.unmodifiableSet(EnumSet.copyOf(amenities));
	}
}
