package com.pharmaguide360.exceptions;

/**
 * Thrown when user input or a business rule is violated (invalid e-mail, invalid state change, ...).
 */
public class ValidationException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public ValidationException(String message) {
        super(message);
    }
}
