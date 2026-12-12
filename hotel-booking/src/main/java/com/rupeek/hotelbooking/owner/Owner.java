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
import lombok.Getter;

/**
 * A property owner. Owns identity ({@code id}, timestamps) via
 * {@link AuditableEntity}.
 *
 * <p>The constructor normalizes and fails fast on null/blank input; the Bean
 * Validation annotations ({@code @NotBlank}, {@code @Email}) provide the
 * framework-level checks at the API boundary.
 */
@Getter
@Entity
@Table(name = "owners",
		uniqueConstraints = @UniqueConstraint(name = "uk_owners_email", columnNames = "email"))
public class Owner extends AuditableEntity {

	/**
	 * Strict E.164 phone rule: a mandatory {@code +} followed by 1&ndash;15
	 * digits. Spaces, hyphens, parentheses, dots and any other separators are not
	 * permitted. Formatted input is rejected rather than silently rewritten.
	 */
	private static final Pattern PHONE_PATTERN = Pattern.compile("^\\+[1-9][0-9]{0,14}$");

	@NotBlank
	@Column(nullable = false, length = 100)
	private String name;

	@NotBlank
	@Email
	@Column(nullable = false, length = 254)
	private String email;

	@NotBlank
	@Column(nullable = false, length = 32)
	private String phone;

	/** Required by JPA; not for application use. */
	protected Owner() {
	}

	public Owner(String name, String email, String phone) {
		this.name = normalizeName(name);
		this.email = normalizeEmail(email);
		this.phone = validatePhone(phone);
	}

	private static String normalizeName(String name) {
		return requireNonBlank(name, "name").strip();
	}

	private static String normalizeEmail(String email) {
		return requireNonBlank(email, "email").strip().toLowerCase(Locale.ROOT);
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
