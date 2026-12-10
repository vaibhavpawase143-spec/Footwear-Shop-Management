package com.footwear.saas.modules.auth.validation;

import java.util.Set;
import java.util.regex.Pattern;

public final class PasswordPolicyValidator {

    private static final int MIN_LENGTH = 8;
    private static final int MAX_LENGTH = 100;

    private static final Pattern UPPERCASE_PATTERN = Pattern.compile("[A-Z]");
    private static final Pattern LOWERCASE_PATTERN = Pattern.compile("[a-z]");
    private static final Pattern DIGIT_PATTERN = Pattern.compile("[0-9]");
    private static final Pattern SPECIAL_CHAR_PATTERN = Pattern.compile("[!@#$%^&*()_+\\-=\\[\\]{};':\"\\\\|,.<>\\/?]");

    private static final Set<String> COMMON_PASSWORDS = Set.of(
            "password", "password123", "password123!", "password1234",
            "12345678", "123456789", "1234567890",
            "qwerty123", "qwertyuiop", "admin123", "admin123!",
            "welcome123", "welcome123!", "footwear123", "letmein123",
            "iloveyou123", "pass1234", "shopowner123", "retail123"
    );

    private PasswordPolicyValidator() {
    }

    public static void validate(String password) {
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("Password is required and cannot be blank");
        }

        if (password.length() < MIN_LENGTH) {
            throw new IllegalArgumentException("Password must be at least " + MIN_LENGTH + " characters long");
        }

        if (password.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("Password must not exceed " + MAX_LENGTH + " characters");
        }

        if (!UPPERCASE_PATTERN.matcher(password).find()) {
            throw new IllegalArgumentException("Password must contain at least one uppercase letter (A-Z)");
        }

        if (!LOWERCASE_PATTERN.matcher(password).find()) {
            throw new IllegalArgumentException("Password must contain at least one lowercase letter (a-z)");
        }

        if (!DIGIT_PATTERN.matcher(password).find()) {
            throw new IllegalArgumentException("Password must contain at least one digit (0-9)");
        }

        if (!SPECIAL_CHAR_PATTERN.matcher(password).find()) {
            throw new IllegalArgumentException("Password must contain at least one special character (!@#$%^&* etc.)");
        }

        if (COMMON_PASSWORDS.contains(password.trim().toLowerCase())) {
            throw new IllegalArgumentException("Password is too common or predictable. Please choose a more secure password");
        }
    }

    public static boolean isValid(String password) {
        try {
            validate(password);
            return true;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }
}

