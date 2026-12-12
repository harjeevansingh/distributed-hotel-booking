package com.rupeek.hotelbooking.property;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Persistence access for {@link Property}.
 */
public interface PropertyRepository extends JpaRepository<Property, UUID> {
}
