package com.rupeek.hotelbooking.common.persistence;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * Enables Spring Data JPA auditing so that {@code @CreatedDate} and
 * {@code @LastModifiedDate} fields (see {@link AuditableEntity}) are populated
 * automatically.
 */
@Configuration
@EnableJpaAuditing
public class JpaAuditingConfig {
}
