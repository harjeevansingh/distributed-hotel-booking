package com.rupeek.hotelbooking.owner.dto;

import java.util.UUID;

import com.rupeek.hotelbooking.owner.Owner;

public record OwnerResponse(
		UUID id,
		String name,
		String email,
		String phone) {

	public static OwnerResponse from(Owner owner) {
		return new OwnerResponse(owner.getId(), owner.getName(), owner.getEmail(), owner.getPhone());
	}
}
