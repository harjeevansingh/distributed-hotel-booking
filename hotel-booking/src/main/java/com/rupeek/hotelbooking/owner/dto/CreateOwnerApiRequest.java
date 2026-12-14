package com.rupeek.hotelbooking.owner.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * API-facing registration payload, mirroring the bean-validation constraints on the
 * {@link com.rupeek.hotelbooking.owner.Owner} entity so an invalid request is rejected
 * at the edge. The domain remains authoritative: email normalization and the strict
 * E.164 phone rule are enforced there.
 */
public record CreateOwnerApiRequest(
		@NotBlank @Size(max = 100) String name,
		@NotBlank @Email @Size(max = 254) String email,
		@NotBlank @Pattern(regexp = "^\\+[1-9][0-9]{0,14}$") String phone) {
}
