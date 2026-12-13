package com.rupeek.hotelbooking.common.web;

/** Wire shape for API errors: the reason plus the HTTP status, never a stack trace. */
public record ApiError(String message, int status) {
}
