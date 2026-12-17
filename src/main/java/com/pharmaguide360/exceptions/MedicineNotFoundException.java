package com.pharmaguide360.exceptions;

/**
 * Thrown when a medicine cannot be found in the medicine catalogue or in a pharmacy.
 */
public class MedicineNotFoundException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public MedicineNotFoundException(String message) {
        super(message);
    }

    public MedicineNotFoundException(int medicineId) {
        super("Medicine not found with id: " + medicineId);
    }
}
