package com.pharmaguide360.gui.controllers;

import com.pharmaguide360.appointments.Appointment;
import com.pharmaguide360.exceptions.UnauthorizedException;
import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.medical.Allergy;
import com.pharmaguide360.medical.MedicalHistory;
import com.pharmaguide360.prescriptions.Prescription;
import com.pharmaguide360.users.Doctor;
import com.pharmaguide360.users.Patient;
import com.pharmaguide360.users.User;
import com.pharmaguide360.users.UserRole;
import java.io.IOException;
import java.util.List;

/**
 * Coordinates doctor patient-workspace viewing and clinical record updates exclusively through
 * {@link com.pharmaguide360.services.AppointmentService},
 * {@link com.pharmaguide360.services.MedicalRecordService}, and
 * {@link com.pharmaguide360.services.PrescriptionService}.
 */
public class DoctorPatientsController {
    public record PatientWorkspaceData(
            Patient patient,
            List<Appointment> appointments,
            MedicalHistory history,
            List<Prescription> prescriptions) {
    }

    private final AppContext context;

    public DoctorPatientsController(AppContext context) {
        this.context = context;
    }

    public Doctor requireCurrentDoctor() {
        User current = context.getSessionContext().getCurrentUser();
        if (!(current instanceof Doctor doctor) || current.getRole() != UserRole.DOCTOR) {
            throw new UnauthorizedException("Doctor role required.");
        }
        return doctor;
    }

    public List<Patient> getAuthorizedPatients() {
        Doctor doctor = requireCurrentDoctor();
        return context.getAppointmentService().getAuthorizedPatientsForDoctor(doctor.getId());
    }

    public PatientWorkspaceData loadPatientWorkspace(int patientId) {
        Doctor doctor = requireCurrentDoctor();
        User target = context.getUserService().findUserById(patientId);
        if (!(target instanceof Patient patient)) {
            throw new ValidationException("Patient not found with id: " + patientId);
        }
        List<Appointment> doctorPatientAppointments = context.getAppointmentService()
                .getDoctorAppointments(doctor.getId()).stream()
                .filter(a -> a.getPatientId() == patientId)
                .toList();
        MedicalHistory history = context.getMedicalRecordService().getHistory(patientId);
        List<Prescription> prescriptions = context.getPrescriptionService().getPatientPrescriptions(patientId);
        return new PatientWorkspaceData(patient, doctorPatientAppointments, history, prescriptions);
    }

    public void addDisease(int patientId, String disease) {
        requireCurrentDoctor();
        context.getMedicalRecordService().addDisease(patientId, disease);
        persist();
    }

    public void updateDisease(int patientId, int index, String newDisease) {
        requireCurrentDoctor();
        context.getMedicalRecordService().updateDisease(patientId, index, newDisease);
        persist();
    }

    public void removeDisease(int patientId, String disease) {
        requireCurrentDoctor();
        if (!context.getMedicalRecordService().removeDisease(patientId, disease)) {
            throw new ValidationException("Condition not found: " + disease);
        }
        persist();
    }

    public Allergy addAllergy(int patientId, String allergen, String reaction, String severity) {
        requireCurrentDoctor();
        Allergy created = context.getMedicalRecordService().addAllergy(patientId, allergen, reaction, severity);
        persist();
        return created;
    }

    public Allergy updateAllergy(int patientId, int allergyId, String reaction, String severity) {
        requireCurrentDoctor();
        Allergy updated = context.getMedicalRecordService().updateAllergy(patientId, allergyId, reaction, severity);
        persist();
        return updated;
    }

    public void removeAllergy(int patientId, int allergyId) {
        requireCurrentDoctor();
        context.getMedicalRecordService().removeAllergy(patientId, allergyId);
        persist();
    }

    public void addSurgery(int patientId, String surgery) {
        requireCurrentDoctor();
        context.getMedicalRecordService().addSurgery(patientId, surgery);
        persist();
    }

    public void addMedicalNote(int patientId, String note) {
        requireCurrentDoctor();
        context.getMedicalRecordService().addMedicalNote(patientId, note);
        persist();
    }

    public void updateMedicalNote(int patientId, int index, String newNote) {
        requireCurrentDoctor();
        context.getMedicalRecordService().updateMedicalNote(patientId, index, newNote);
        persist();
    }

    public void removeMedicalNote(int patientId, int index) {
        requireCurrentDoctor();
        context.getMedicalRecordService().removeMedicalNote(patientId, index);
        persist();
    }

    private void persist() {
        try {
            context.save();
        } catch (IOException ex) {
            throw new ValidationException("Saved in memory, but failed to write data file: " + ex.getMessage());
        }
    }
}
