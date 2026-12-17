package com.pharmaguide360.gui.controllers;

import com.pharmaguide360.appointments.Appointment;
import com.pharmaguide360.appointments.AppointmentStatus;
import com.pharmaguide360.exceptions.UnauthorizedException;
import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.users.Admin;
import com.pharmaguide360.users.Doctor;
import com.pharmaguide360.users.User;
import com.pharmaguide360.users.UserRole;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;

/**
 * Coordinates administrator doctor-management operations using
 * {@link com.pharmaguide360.services.UserService} and {@link com.pharmaguide360.services.AppointmentService}.
 */
public class AdminDoctorsController {
    public record DoctorRow(
            Doctor doctor,
            int totalAppointments,
            long pendingAppointments,
            long completedAppointments) {
    }

    private final AppContext context;

    public AdminDoctorsController(AppContext context) {
        this.context = context;
    }

    public Admin requireCurrentAdmin() {
        User current = context.getSessionContext().getCurrentUser();
        if (!(current instanceof Admin admin) || current.getRole() != UserRole.ADMIN) {
            throw new UnauthorizedException("Administrator role required.");
        }
        return admin;
    }

    public List<DoctorRow> searchDoctors(String keyword) {
        requireCurrentAdmin();
        String needle = keyword == null ? "" : keyword.trim().toLowerCase();
        return context.getUserService().getUsersByRole(UserRole.DOCTOR).stream()
                .filter(Doctor.class::isInstance)
                .map(Doctor.class::cast)
                .filter(d -> needle.isEmpty()
                        || d.getName().toLowerCase().contains(needle)
                        || d.getSpecialization().toLowerCase().contains(needle)
                        || d.getEmail().toLowerCase().contains(needle))
                .map(d -> {
                    List<Appointment> appts = context.getAppointmentService().getDoctorAppointments(d.getId());
                    long pending = appts.stream().filter(a -> a.getStatus() == AppointmentStatus.PENDING).count();
                    long completed = appts.stream().filter(a -> a.getStatus() == AppointmentStatus.COMPLETED).count();
                    return new DoctorRow(d, appts.size(), pending, completed);
                })
                .toList();
    }

    public Doctor updateDoctorDetails(int doctorId, String name, String phone,
                                      String specialization, BigDecimal fee) {
        requireCurrentAdmin();
        Doctor updated = context.getUserService().updateDoctorProfile(
                doctorId, name, phone, specialization, fee);
        persist();
        return updated;
    }

    public void setDoctorActive(int doctorId, boolean active) {
        requireCurrentAdmin();
        if (active) {
            context.getUserService().reactivateUser(doctorId);
        } else {
            context.getUserService().deactivateUser(doctorId);
        }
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
