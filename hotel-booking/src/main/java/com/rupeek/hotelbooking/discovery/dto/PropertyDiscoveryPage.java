package com.rupeek.hotelbooking.discovery.dto;

import java.util.List;

public record PropertyDiscoveryPage(
		List<PropertyDiscoveryView> content,
		int page,
		int size,
		long totalElements,
		int totalPages) {
}
