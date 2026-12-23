package com.library.service;

import java.util.Locale;
import java.util.regex.Pattern;

record Profile(String first, String last, String email) {
    private static final Pattern EMAIL = Pattern.compile(
            "[a-z0-9_%+-]+(?:[.][a-z0-9_%+-]+)*@"
            + "(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?[.])+[a-z]{2,63}");

    static Profile validate(String firstName, String lastName, String email,
                            String password, String confirmation) {
        String first = name(firstName);
        String last = name(lastName);
        String address = email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
        if (address.length() > 150 || !EMAIL.matcher(address).matches()) {
            throw new IllegalArgumentException("Enter a valid email address up to 150 characters.");
        }
        int length = password == null ? 0 : password.codePointCount(0, password.length());
        if (length < 15 || length > 128 || password.isBlank()) {
            throw new IllegalArgumentException("Use 15 to 128 characters for the password.");
        }
        if (!password.equals(confirmation)) {
            throw new IllegalArgumentException("The two passwords do not match.");
        }

        return new Profile(first, last, address);
    }

    private static String name(String raw) {
        String value = raw == null ? "" : raw.strip();
        if (value.isBlank() || value.length() > 100 || value.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Enter a first and last name, up to 100 characters each.");
        }
        return value;
    }
}
