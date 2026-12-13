package com.rupeek.hotelbooking.owner;

import java.util.Locale;
import java.util.regex.Pattern;

import com.rupeek.hotelbooking.common.persistence.AuditableEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;

@Getter
@Entity
@Table(name = "owners",
		uniqueConstraints = @UniqueConstraint(name = "uk_owners_email", columnNames = "email"))
public class Owner extends AuditableEntity {

	private static final int MAX_NAME_LENGTH = 100;
	private static final int MAX_EMAIL_LENGTH = 254;

	/**
	 * Strict E.164 phone rule: a mandatory {@code +} followed by 1&ndash;15
	 * digits. Spaces, hyphens, parentheses, dots and any other separators are not
	 * permitted. Formatted input is rejected rather than silently rewritten.
	 */
	private static final String PHONE_REGEX = "^\\+[1-9][0-9]{0,14}$";
	private static final Pattern PHONE_PATTERN = Pattern.compile(PHONE_REGEX);

	/** Pragmatic email shape: local part, '@', then a dotted domain with a 2+ letter TLD. */
	private static final String EMAIL_REGEX = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$";
	private static final Pattern EMAIL_PATTERN = Pattern.compile(EMAIL_REGEX);

	@NotBlank
	@Size(max = MAX_NAME_LENGTH)
	@Column(nullable = false, length = MAX_NAME_LENGTH)
	private String name;

	@NotBlank
	@Email
	@Size(max = MAX_EMAIL_LENGTH)
	@Column(nullable = false, length = MAX_EMAIL_LENGTH)
	private String email;

	@NotBlank
	@jakarta.validation.constraints.Pattern(regexp = PHONE_REGEX)
	@Column(nullable = false, length = 32)
	private String phone;

	protected Owner() {
	}

	public Owner(String name, String email, String phone) {
		String normalizedName = normalizeName(name);
		String normalizedEmail = normalizeEmail(email);
		String normalizedPhone = validatePhone(phone);

		this.name = normalizedName;
		this.email = normalizedEmail;
		this.phone = normalizedPhone;
	}

	private static String normalizeName(String name) {
		String normalized = requireNonBlank(name, "name").strip();
		if (normalized.length() > MAX_NAME_LENGTH) {
			throw new IllegalArgumentException("name must not exceed " + MAX_NAME_LENGTH + " characters");
		}
		return normalized;
	}

	private static String normalizeEmail(String email) {
		String normalized = requireNonBlank(email, "email").strip().toLowerCase(Locale.ROOT);
		if (normalized.length() > MAX_EMAIL_LENGTH) {
			throw new IllegalArgumentException("email must not exceed " + MAX_EMAIL_LENGTH + " characters");
		}
		if (!EMAIL_PATTERN.matcher(normalized).matches()) {
			throw new IllegalArgumentException("email must be a syntactically valid address: " + email);
		}
		return normalized;
	}

	private static String validatePhone(String phone) {
		if (phone == null || phone.isBlank()) {
			throw new IllegalArgumentException("phone must not be null or blank");
		}
		if (!PHONE_PATTERN.matcher(phone).matches()) {
			throw new IllegalArgumentException("phone must be in canonical E.164 format "
					+ "(a leading '+' followed by 1-15 digits), e.g. +919876543210: " + phone);
		}
		return phone;
	}

	private static String requireNonBlank(String value, String field) {
		if (value == null || value.isBlank()) {
			throw new IllegalArgumentException(field + " must not be null or blank");
		}
		return value;
	}

}
