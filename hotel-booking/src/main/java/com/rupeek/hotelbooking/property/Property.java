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

	/**
	 * Owning owner, referenced by a plain {@code UUID} rather than a JPA
	 * association.
	 */
	@Column(name = "owner_id", nullable = false)
	private UUID ownerId;

	@Column(nullable = false, length = 150)
	private String name;

	@Column(length = 2000)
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

	/** Required by JPA; not for application use. */
	protected Property() {
	}

	/** Creates a property with the default {@link PropertyStatus#ACTIVE} status. */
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
		this.ownerId = ownerId;
		this.name = requireValidName(name);
		this.description = description;
		this.location = requireValidLocation(location);
		this.amenities = immutableAmenities(amenities);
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
		Location validatedLocation = requireValidLocation(location);
		Set<Amenity> validatedAmenities = immutableAmenities(amenities);

		this.name = validatedName;
		this.description = description;
		this.location = validatedLocation;
		this.amenities = validatedAmenities;
	}

	/** Marks this property active. Idempotent: activating an active property is a no-op. */
	public void activate() {
		this.status = PropertyStatus.ACTIVE;
	}

	/** Marks this property inactive. Idempotent: deactivating an inactive property is a no-op. */
	public void deactivate() {
		this.status = PropertyStatus.INACTIVE;
	}

	private static String requireValidName(String name) {
		if (name == null || name.isBlank()) {
			throw new IllegalArgumentException("name must not be null or blank");
		}
		return name.strip();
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
