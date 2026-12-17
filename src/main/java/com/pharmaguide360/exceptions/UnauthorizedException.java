package com.pharmaguide360.exceptions;

/**
 * Thrown when an unauthenticated or unauthorized user attempts a protected operation.
 */
public class UnauthorizedException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public UnauthorizedException(String message) {
        super(message);
    }
}
