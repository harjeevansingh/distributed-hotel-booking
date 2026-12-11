package com.rupeek.hotelbooking.common.persistence;

import java.util.UUID;

import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;

/**
 * Base class for all persistent entities, providing the surrogate identity.
 *
 * <p>Uses field-based JPA access (the annotations sit on the fields). Subclasses
 * inherit the {@code id} mapping via {@link MappedSuperclass} and remain free to
 * define their own state.
 */
@Getter
@MappedSuperclass
public abstract class BaseEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	/** Required by JPA; not for application use. */
	protected BaseEntity() {
	}

}
