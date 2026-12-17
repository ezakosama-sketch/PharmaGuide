package com.pharmaguide360.exceptions;

/**
 * Thrown when an appointment slot is already taken (double booking).
 */
public class AppointmentConflictException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public AppointmentConflictException(String message) {
        super(message);
    }
}
