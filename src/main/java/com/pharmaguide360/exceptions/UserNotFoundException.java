package com.pharmaguide360.exceptions;

/**
 * Thrown when a user (patient, doctor or admin) cannot be found.
 */
public class UserNotFoundException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public UserNotFoundException(String message) {
        super(message);
    }

    public UserNotFoundException(int userId) {
        super("User not found with id: " + userId);
    }
}
