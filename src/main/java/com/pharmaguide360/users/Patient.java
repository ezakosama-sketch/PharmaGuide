package com.pharmaguide360.users;

import com.pharmaguide360.appointments.Appointment;
import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.medical.MedicalHistory;
import com.pharmaguide360.prescriptions.Prescription;
import com.pharmaguide360.utilities.InputValidator;
import java.time.LocalDate;
import java.util.List;

/**
 * A patient account. Patients own appointments, prescriptions, a medical history and orders
 * (these are linked by patient id and kept in the services/database, not inside this class).
 */
public class Patient extends User {
    private static final long serialVersionUID = 1L;

    private final LocalDate dateOfBirth;
    private String gender;
    private String address;

    public Patient(int id, String name, String email, String phone, String passwordHash,
                   String passwordSalt, LocalDate dateOfBirth, String gender, String address) {
        super(id, name, email, phone, passwordHash, passwordSalt);
        if (dateOfBirth == null || dateOfBirth.isAfter(LocalDate.now())) {
            throw new ValidationException("Date of birth must be a date in the past.");
        }
        this.dateOfBirth = dateOfBirth;
        this.gender = InputValidator.requireNonBlank("Gender", gender);
        this.address = InputValidator.requireNonBlank("Address", address);
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public String getGender() {
        return gender;
    }

    public String getAddress() {
        return address;
    }

    /** Updates the editable profile fields. A null or blank argument keeps the current value. */
    public void updateProfile(String name, String phone, String address) {
        if (name != null && !name.isBlank()) {
            setName(name);
        }
        if (phone != null && !phone.isBlank()) {
            setPhone(phone);
        }
        if (address != null && !address.isBlank()) {
            this.address = address.trim();
        }
    }

    @Override
    public String displayInfo() {
        return baseInfo() + System.lineSeparator()
                + "Date of birth: " + dateOfBirth + System.lineSeparator()
                + "Gender: " + gender + System.lineSeparator()
                + "Address: " + address;
    }

    @Override
    public UserRole getRole() {
        return UserRole.PATIENT;
    }

    /** Formats the given appointments (already filtered for this patient). */
    public String viewAppointments(List<Appointment> appointments) {
        if (appointments.isEmpty()) {
            return "You have no appointments.";
        }
        StringBuilder sb = new StringBuilder();
        for (Appointment a : appointments) {
            sb.append(a.getAppointmentDetails()).append(System.lineSeparator());
        }
        return sb.toString().trim();
    }

    /** Formats this patient's medical history. */
    public String viewMedicalHistory(MedicalHistory history) {
        if (history == null || history.getPatientId() != getId()) {
            return "No medical history is recorded for this patient.";
        }
        return history.getMedicalHistory();
    }

    /** Formats the given prescriptions (already filtered for this patient). */
    public String viewPrescriptions(List<Prescription> prescriptions) {
        if (prescriptions.isEmpty()) {
            return "You have no prescriptions.";
        }
        StringBuilder sb = new StringBuilder();
        for (Prescription p : prescriptions) {
            sb.append(p.getPrescriptionDetails()).append(System.lineSeparator());
        }
        return sb.toString().trim();
    }
}
