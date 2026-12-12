package com.rupeek.hotelbooking.owner;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.rupeek.hotelbooking.owner.exception.OwnerAlreadyExistsException;

/**
 * Registration of property owners.
 */
@Service
public class OwnerService {

	private final OwnerRepository ownerRepository;

	public OwnerService(OwnerRepository ownerRepository) {
		this.ownerRepository = ownerRepository;
	}

	/**
	 * Creates and persists a new {@link Owner}.
	 *
	 * <p>The {@link Owner} is constructed first so its normalization and
	 * validation run before any persistence interaction. The email is unique; a
	 * duplicate is rejected with {@link OwnerAlreadyExistsException}.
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
