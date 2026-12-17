package com.pharmaguide360.prescriptions;

import com.pharmaguide360.exceptions.ValidationException;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * A prescription written by one doctor for one patient. It owns its items (composition).
 */
public class Prescription implements Serializable {
    private static final long serialVersionUID = 1L;

    private final int prescriptionId;
    private final int patientId;
    private final int doctorId;
    private final LocalDate prescriptionDate;
    private final List<PrescriptionItem> items = new ArrayList<>();
    private final String notes;

    public Prescription(int prescriptionId, int patientId, int doctorId, LocalDate prescriptionDate,
                        String notes) {
        if (prescriptionDate == null) {
            throw new ValidationException("Prescription date is required.");
        }
        this.prescriptionId = prescriptionId;
        this.patientId = patientId;
        this.doctorId = doctorId;
        this.prescriptionDate = prescriptionDate;
        this.notes = notes == null ? "" : notes.trim();
    }

    public int getPrescriptionId() {
        return prescriptionId;
    }

    public int getPatientId() {
        return patientId;
    }

    public int getDoctorId() {
        return doctorId;
    }

    public LocalDate getPrescriptionDate() {
        return prescriptionDate;
    }

    public String getNotes() {
        return notes;
    }

    public List<PrescriptionItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    /** Adds a line; the same medicine cannot appear twice in one prescription. */
    public void addMedicine(PrescriptionItem item) {
        if (item == null) {
            throw new ValidationException("Prescription item is required.");
        }
        boolean duplicate = items.stream().anyMatch(i -> i.getMedicineId() == item.getMedicineId());
        if (duplicate) {
            throw new ValidationException("Medicine " + item.getMedicineId()
                    + " is already part of this prescription.");
        }
        items.add(item);
    }

    /** Removes the line with the given item id; returns false if there is no such line. */
    public boolean removeMedicine(int itemId) {
        return items.removeIf(i -> i.getItemId() == itemId);
    }

    public Optional<PrescriptionItem> findItem(int itemId) {
        return items.stream().filter(i -> i.getItemId() == itemId).findFirst();
    }

    public int getTotalItems() {
        return items.size();
    }

    public String getPrescriptionDetails() {
        String nl = System.lineSeparator();
        StringBuilder sb = new StringBuilder("Prescription #" + prescriptionId + " | " + prescriptionDate
                + " | patient " + patientId + " | doctor " + doctorId + " | items: " + items.size());
        if (!notes.isEmpty()) {
            sb.append(nl).append("  Notes: ").append(notes);
        }
        for (PrescriptionItem item : items) {
            sb.append(nl).append("  - ").append(item.getItemDetails());
        }
        return sb.toString();
    }
}
