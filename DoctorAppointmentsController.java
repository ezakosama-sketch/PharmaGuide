package com.pharmaguide360.gui.controllers;

import com.pharmaguide360.appointments.Appointment;
import com.pharmaguide360.appointments.AppointmentStatus;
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
import java.util.Optional;

/**
 * Coordinates doctor appointment viewing, filtering, confirming, completing, cancelling,
 * and rescheduling strictly through {@link com.pharmaguide360.services.AppointmentService}.
 */
public class DoctorAppointmentsController {
    private final AppContext context;

    public DoctorAppointmentsController(AppContext context) {
        this.context = context;
    }

    public Doctor requireCurrentDoctor() {
        User current = context.getSessionContext().getCurrentUser();
        if (!(current instanceof Doctor doctor) || current.getRole() != UserRole.DOCTOR) {
            throw new UnauthorizedException("Doctor role required.");
        }
        return doctor;
    }

    public List<Appointment> getAppointments(String keyword, LocalDate dateFilter, AppointmentStatus statusFilter) {
        Doctor doctor = requireCurrentDoctor();
        String needle = keyword == null ? "" : keyword.trim().toLowerCase();
        return context.getAppointmentService().getDoctorAppointments(doctor.getId()).stream()
                .filter(a -> dateFilter == null || a.getDate().equals(dateFilter))
                .filter(a -> statusFilter == null || a.getStatus() == statusFilter)
                .filter(a -> {
                    if (needle.isEmpty()) {
                        return true;
                    }
                    Patient patient = findPatientQuietly(a.getPatientId()).orElse(null);
                    String pName = patient != null ? patient.getName().toLowerCase() : "";
                    String pEmail = patient != null ? patient.getEmail().toLowerCase() : "";
                    String notes = a.getNotes() == null ? "" : a.getNotes().toLowerCase();
                    return pName.contains(needle) || pEmail.contains(needle) || notes.contains(needle)
                            || String.valueOf(a.getAppointmentId()).equals(needle);
                })
                .toList();
    }

    public Optional<Patient> findPatientQuietly(int patientId) {
        try {
            User user = context.getUserService().findUserById(patientId);
            return user instanceof Patient p ? Optional.of(p) : Optional.empty();
        } catch (RuntimeException ex) {
            return Optional.empty();
        }
    }

    public String getPatientName(int patientId) {
        return findPatientQuietly(patientId).map(Patient::getName).orElse("#" + patientId);
    }

    public List<LocalTime> getAvailableSlotsForReschedule(int appointmentId, LocalDate newDate) {
        requireCurrentDoctor();
        return context.getAppointmentService().getAvailableSlotsForReschedule(appointmentId, newDate);
    }

    public Appointment confirmAppointment(int appointmentId) {
        requireCurrentDoctor();
        Appointment updated = context.getAppointmentService().confirmAppointment(appointmentId);
        persist();
        return updated;
    }

    public Appointment completeAppointment(int appointmentId) {
        requireCurrentDoctor();
        Appointment updated = context.getAppointmentService().completeAppointment(appointmentId);
        persist();
        return updated;
    }

    public Appointment cancelAppointment(int appointmentId) {
        requireCurrentDoctor();
        Appointment updated = context.getAppointmentService().cancelAppointment(appointmentId);
        persist();
        return updated;
    }

    public Appointment rescheduleAppointment(int appointmentId, LocalDate newDate, LocalTime newTime) {
        requireCurrentDoctor();
        Appointment updated = context.getAppointmentService().rescheduleAppointment(appointmentId, newDate, newTime);
        persist();
        return updated;
    }

    private void persist() {
        try {
            context.save();
        } catch (IOException ex) {
            throw new ValidationException("Saved in memory, but failed to write data file: " + ex.getMessage());
        }
    }
}
