package com.nguyencongnhat.fincore.identity.domain;

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

public record Email(String value) {
    private static final Pattern PATTERN =
            Pattern.compile("^[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}$", Pattern.CASE_INSENSITIVE);

    public Email {
        Objects.requireNonNull(value, "email must not be null");
        value = value.strip().toLowerCase(Locale.ROOT);
        if (value.length() > 320 || !PATTERN.matcher(value).matches()) {
            throw new IllegalArgumentException("email is invalid");
        }
    }
}
