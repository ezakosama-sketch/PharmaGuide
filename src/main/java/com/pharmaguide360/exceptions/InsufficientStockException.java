package com.pharmaguide360.exceptions;

/**
 * Thrown when the requested quantity is higher than the quantity available in stock.
 */
public class InsufficientStockException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    private final int medicineId;
    private final int requested;
    private final int available;

    public InsufficientStockException(int medicineId, int requested, int available) {
        super("Insufficient stock for medicine " + medicineId + ": requested " + requested
                + ", available " + available);
        this.medicineId = medicineId;
        this.requested = requested;
        this.available = available;
    }

    public int getMedicineId() {
        return medicineId;
    }

    public int getRequested() {
        return requested;
    }

    public int getAvailable() {
        return available;
    }
}
