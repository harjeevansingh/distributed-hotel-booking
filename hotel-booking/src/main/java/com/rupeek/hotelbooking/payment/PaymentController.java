package com.rupeek.hotelbooking.payment;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.rupeek.hotelbooking.payment.dto.CreatePaymentRequest;
import com.rupeek.hotelbooking.payment.dto.PaymentResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/payments")
public class PaymentController {

	private final PaymentService paymentService;

	public PaymentController(PaymentService paymentService) {
		this.paymentService = paymentService;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public PaymentResponse pay(@Valid @RequestBody CreatePaymentRequest request) {
		return PaymentResponse.from(paymentService.processPayment(request));
	}
}
