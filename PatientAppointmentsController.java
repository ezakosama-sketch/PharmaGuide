package com.pharmaguide360.gui.controllers;

import com.pharmaguide360.appointments.Appointment;
import com.pharmaguide360.exceptions.UnauthorizedException;
import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.users.Doctor;
import com.pharmaguide360.users.Patient;
import com.pharmaguide360.users.User;
import com.pharmaguide360.users.UserRole;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Mediates all Patient appointment workflows through the session-aware {@link com.pharmaguide360.services.AppointmentService}.
 */
public class PatientAppointmentsController {
    private final AppContext context;

    public PatientAppointmentsController(AppContext context) {
        this.context = context;
    }

    private Patient requirePatient() {
        User current = context.getSessionContext().getCurrentUser();
        if (!(current instanceof Patient patient) || current.getRole() != UserRole.PATIENT || !current.isActive()) {
            throw new UnauthorizedException("Patient role required.");
        }
        return patient;
    }

    public List<Doctor> searchDoctors(String keyword) {
        requirePatient();
        return context.getAppointmentService().searchDoctors(keyword);
    }

    public List<LocalTime> getAvailableSlots(int doctorId, LocalDate date) {
        requirePatient();
        return context.getAppointmentService().getAvailableSlots(doctorId, date);
    }

    public Appointment bookAppointment(int doctorId, LocalDate date, LocalTime time, String notes) {
        Patient patient = requirePatient();
        Appointment appointment = context.getAppointmentService().bookAppointment(
                patient.getId(), doctorId, date, time, notes);
        persist();
        return appointment;
    }

    public List<Appointment> getMyAppointments() {
        Patient patient = requirePatient();
        return context.getAppointmentService().getPatientAppointments(patient.getId());
    }

    public Appointment rescheduleAppointment(int appointmentId, LocalDate newDate, LocalTime newTime) {
        Patient patient = requirePatient();
        Appointment existing = context.getAppointmentService().getAppointmentById(appointmentId);
        if (existing.getPatientId() != patient.getId()) {
            throw new UnauthorizedException("Patients can only reschedule their own appointments.");
        }
        Appointment updated = context.getAppointmentService().rescheduleAppointment(appointmentId, newDate, newTime);
        persist();
        return updated;
    }

    public Appointment cancelAppointment(int appointmentId) {
        Patient patient = requirePatient();
        Appointment existing = context.getAppointmentService().getAppointmentById(appointmentId);
        if (existing.getPatientId() != patient.getId()) {
            throw new UnauthorizedException("Patients can only cancel their own appointments.");
        }
        Appointment updated = context.getAppointmentService().cancelAppointment(appointmentId);
        persist();
        return updated;
    }

    private void persist() {
        try {
            context.save();
        } catch (IOException e) {
            throw new ValidationException("Failed to save data: " + e.getMessage());
        }
    }
}
