package com.pharmaguide360.utilities;

import com.pharmaguide360.exceptions.ValidationException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;

/**
 * Static helper methods used to validate and parse user input.
 * Every failure is reported with a {@link ValidationException} carrying a clear message.
 */
public final class InputValidator {
    private static final Pattern EMAIL = Pattern.compile(
            "^[A-Za-z0-9_%+-]+(\\.[A-Za-z0-9_%+-]+)*@[A-Za-z0-9]([A-Za-z0-9-]*[A-Za-z0-9])?"
            + "(\\.[A-Za-z0-9]([A-Za-z0-9-]*[A-Za-z0-9])?)*\\.[A-Za-z]{2,}$");
    private static final Pattern PHONE = Pattern.compile("^\\+?[0-9]{7,15}$");

    private InputValidator() {
    }

    public static boolean isValidEmail(String email) {
        if (email == null) {
            return false;
        }
        String trimmed = email.trim();
        if (trimmed.length() > 254 || !EMAIL.matcher(trimmed).matches()) {
            return false;
        }
        int at = trimmed.indexOf('@');
        return at > 0 && at <= 64;
    }

    public static boolean isValidPhone(String phone) {
        if (phone == null) {
            return false;
        }
        String trimmed = phone.trim();
        if (trimmed.contains("()")) {
            return false;
        }
        String normalized = normalizePhone(trimmed);
        if (!PHONE.matcher(normalized).matches()) {
            return false;
        }
        String digits = normalized.startsWith("+") ? normalized.substring(1) : normalized;
        return digits.chars().anyMatch(ch -> ch != '0');
    }

    private static String normalizePhone(String phone) {
        return phone.trim().replaceAll("[\\s\\-()]", "");
    }

    public static String requireNonBlank(String fieldName, String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new ValidationException(fieldName + " must not be empty.");
        }
        return value.trim();
    }

    /** Validates the e-mail and returns it trimmed and in lower case. */
    public static String requireValidEmail(String email) {
        if (!isValidEmail(email)) {
            throw new ValidationException("Invalid email address: " + email);
        }
        return email.trim().toLowerCase();
    }

    /** Validates the phone number and returns it without spaces, dashes or brackets. */
    public static String requireValidPhone(String phone) {
        if (!isValidPhone(phone)) {
            throw new ValidationException("Invalid phone number (7-15 digits, optional leading +): " + phone);
        }
        return normalizePhone(phone);
    }

    /** A valid password has at least 8 characters, one letter and one digit. */
    public static void requireValidPassword(String password) {
        if (password == null || password.length() < 8) {
            throw new ValidationException("Password must contain at least 8 characters.");
        }
        boolean hasLetter = password.chars().anyMatch(Character::isLetter);
        boolean hasDigit = password.chars().anyMatch(Character::isDigit);
        if (!hasLetter || !hasDigit) {
            throw new ValidationException("Password must contain at least one letter and one digit.");
        }
    }

    public static int requirePositive(String fieldName, int value) {
        if (value <= 0) {
            throw new ValidationException(fieldName + " must be greater than zero.");
        }
        return value;
    }

    public static int requireNonNegative(String fieldName, int value) {
        if (value < 0) {
            throw new ValidationException(fieldName + " must not be negative.");
        }
        return value;
    }

    /** Validates a money amount (must be non-null and not negative) and rounds it to 2 decimals. */
    public static BigDecimal requireMoney(String fieldName, BigDecimal value) {
        if (value == null) {
            throw new ValidationException(fieldName + " is required.");
        }
        if (value.signum() < 0) {
            throw new ValidationException(fieldName + " must not be negative.");
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    public static int parseInt(String fieldName, String raw) {
        try {
            return Integer.parseInt(raw == null ? "" : raw.trim());
        } catch (NumberFormatException e) {
            throw new ValidationException(fieldName + " must be a whole number.");
        }
    }

    public static BigDecimal parseMoney(String fieldName, String raw) {
        try {
            return requireMoney(fieldName, new BigDecimal(raw == null ? "" : raw.trim()));
        } catch (NumberFormatException e) {
            throw new ValidationException(fieldName + " must be a valid amount, e.g. 12.50.");
        }
    }

    public static LocalDate parseDate(String raw) {
        try {
            return LocalDate.parse(raw == null ? "" : raw.trim());
        } catch (DateTimeParseException e) {
            throw new ValidationException("Date must use the format yyyy-MM-dd, e.g. 2030-01-31.");
        }
    }

    public static LocalTime parseTime(String raw) {
        try {
            return LocalTime.parse(raw == null ? "" : raw.trim());
        } catch (DateTimeParseException e) {
            throw new ValidationException("Time must use the format HH:mm, e.g. 09:30.");
        }
    }
}
