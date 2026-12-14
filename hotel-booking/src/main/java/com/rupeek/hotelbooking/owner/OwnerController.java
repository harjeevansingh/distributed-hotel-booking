package com.rupeek.hotelbooking.owner;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.rupeek.hotelbooking.owner.dto.CreateOwnerApiRequest;
import com.rupeek.hotelbooking.owner.dto.OwnerResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/owners")
public class OwnerController {

	private final OwnerService ownerService;

	public OwnerController(OwnerService ownerService) {
		this.ownerService = ownerService;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public OwnerResponse register(@Valid @RequestBody CreateOwnerApiRequest request) {
		return OwnerResponse.from(ownerService.createOwner(request.name(), request.email(), request.phone()));
	}
}
