package com.rupeek.hotelbooking.property;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PropertyRepository extends JpaRepository<Property, UUID> {
}
