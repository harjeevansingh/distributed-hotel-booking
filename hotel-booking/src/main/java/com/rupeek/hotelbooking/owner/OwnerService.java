package com.rupeek.hotelbooking.owner;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.rupeek.hotelbooking.owner.exception.OwnerAlreadyExistsException;

@Service
public class OwnerService {

	private final OwnerRepository ownerRepository;

	public OwnerService(OwnerRepository ownerRepository) {
		this.ownerRepository = ownerRepository;
	}

	/**
	 * Builds the {@link Owner} first so its normalization and validation run before
	 * any repository interaction.
	 */
	@Transactional
	public Owner createOwner(String name, String email, String phone) {
		Owner owner = new Owner(name, email, phone);
		if (ownerRepository.existsByEmail(owner.getEmail())) {
			throw new OwnerAlreadyExistsException("Owner already exists with email: " + owner.getEmail());
		}
		return ownerRepository.save(owner);
	}
}
