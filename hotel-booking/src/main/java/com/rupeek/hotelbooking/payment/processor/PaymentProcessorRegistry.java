package com.rupeek.hotelbooking.payment.processor;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.rupeek.hotelbooking.domain.common.PaymentMethod;

/** Resolves the processor for a payment method; a method with no processor is rejected. */
@Component
public class PaymentProcessorRegistry {

	private final Map<PaymentMethod, PaymentProcessor> processors;

	public PaymentProcessorRegistry(List<PaymentProcessor> processors) {
		this.processors = processors.stream()
				.collect(Collectors.toUnmodifiableMap(PaymentProcessor::method, Function.identity()));
	}

	public PaymentProcessor resolve(PaymentMethod method) {
		PaymentProcessor processor = processors.get(method);
		if (processor == null) {
			throw new IllegalArgumentException("Unsupported payment method: " + method);
		}
		return processor;
	}
}
