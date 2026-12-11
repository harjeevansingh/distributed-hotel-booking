package com.rupeek.hotelbooking.common.persistence;

import java.time.Instant;

import lombok.Getter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.MappedSuperclass;

/**
 * Base class for entities that carry creation and modification timestamps.
 *
 * <p>The timestamps are populated automatically by Spring Data JPA auditing via
 * {@link AuditingEntityListener}; there are deliberately no setters. Auditing
 * must be enabled for these fields to be filled (see {@code JpaAuditingConfig}).
 */
@Getter
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class AuditableEntity extends BaseEntity {

	@CreatedDate
	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@LastModifiedDate
	@Column(nullable = false)
	private Instant updatedAt;

	/** Required by JPA; not for application use. */
	protected AuditableEntity() {
	}

}
