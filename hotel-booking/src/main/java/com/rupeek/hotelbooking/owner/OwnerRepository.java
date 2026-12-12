package com.rupeek.hotelbooking.owner;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Persistence access for {@link Owner}.
 */
public interface OwnerRepository extends JpaRepository<Owner, UUID> {

	boolean existsByEmail(String email);
}
