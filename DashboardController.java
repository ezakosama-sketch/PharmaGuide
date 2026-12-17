package com.pharmaguide360.gui.controllers;

import com.pharmaguide360.appointments.Appointment;
import com.pharmaguide360.appointments.AppointmentStatus;
import com.pharmaguide360.exceptions.UnauthorizedException;
import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.pharmacy.InventoryItem;
import com.pharmaguide360.pharmacy.Order;
import com.pharmaguide360.pharmacy.Pharmacy;
import com.pharmaguide360.prescriptions.MedicationReminder;
import com.pharmaguide360.prescriptions.Prescription;
import com.pharmaguide360.security.AuditEntry;
import com.pharmaguide360.services.AdminAnalyticsService.AnalyticsSnapshot;
import com.pharmaguide360.users.Doctor;
import com.pharmaguide360.users.Patient;
import com.pharmaguide360.users.User;
import com.pharmaguide360.users.UserRole;
import com.pharmaguide360.utilities.InputValidator;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Loads real dashboard data and executes role actions exclusively through session-aware services.
 */
public class DashboardController {
    public record PatientDashboardData(
            Patient patient,
            List<Appointment> appointments,
            List<Prescription> prescriptions,
            List<MedicationReminder> dueReminders,
            List<Order> orders) {
    }

    public record DoctorDashboardData(
            Doctor doctor,
            List<Appointment> appointments,
            long pendingCount,
            long confirmedCount,
            List<Prescription> prescriptions) {
    }

    public record DoctorDashboardMetrics(
            long todayCount,
            long upcomingCount,
            long completedCount,
            int authorizedPatientCount) {
    }

    public record LowStockRow(
            int pharmacyId,
            String pharmacyName,
            int medicineId,
            String medicineName,
            int quantity,
            int minimumStock) {
    }

    public record AdminDashboardData(
            List<User> users,
            int appointmentCount,
            int medicineCount,
            int pharmacyCount,
            int orderCount,
            List<LowStockRow> lowStockRows) {
    }

    private final AppContext context;

    public DashboardController(AppContext context) {
        this.context = context;
    }

    public PatientDashboardData loadPatientDashboard() {
        User current = context.getSessionContext().getCurrentUser();
        if (!(current instanceof Patient patient) || current.getRole() != UserRole.PATIENT) {
            throw new UnauthorizedException("Patient role required.");
        }
        int id = patient.getId();
        return new PatientDashboardData(
                patient,
                context.getAppointmentService().getPatientAppointments(id),
                context.getPrescriptionService().getPatientPrescriptions(id),
                context.getPrescriptionService().getDueReminders(id),
                context.getPharmacyService().getPatientOrders(id)
        );
    }

    public DoctorDashboardData loadDoctorDashboard() {
        User current = context.getSessionContext().getCurrentUser();
        if (!(current instanceof Doctor doctor) || current.getRole() != UserRole.DOCTOR) {
            throw new UnauthorizedException("Doctor role required.");
        }
        int id = doctor.getId();
        List<Appointment> appts = context.getAppointmentService().getDoctorAppointments(id);
        long pending = appts.stream().filter(a -> a.getStatus() == AppointmentStatus.PENDING).count();
        long confirmed = appts.stream().filter(a -> a.getStatus() == AppointmentStatus.CONFIRMED).count();
        return new DoctorDashboardData(
                doctor,
                appts,
                pending,
                confirmed,
                context.getPrescriptionService().getDoctorPrescriptions(id)
        );
    }

    public DoctorDashboardMetrics loadDoctorMetrics(DoctorDashboardData data) {
        LocalDate today = LocalDate.now();
        long todayCount = data.appointments().stream()
                .filter(a -> a.getDate().equals(today) && a.isActiveBooking())
                .count();
        long upcomingCount = data.appointments().stream()
                .filter(a -> a.getDate().isAfter(today) && a.isActiveBooking())
                .count();
        long completedCount = data.appointments().stream()
                .filter(a -> a.getStatus() == AppointmentStatus.COMPLETED)
                .count();
        int patientCount = context.getAppointmentService()
                .getAuthorizedPatientsForDoctor(data.doctor().getId()).size();
        return new DoctorDashboardMetrics(todayCount, upcomingCount, completedCount, patientCount);
    }

    public String resolvePatientName(int patientId) {
        try {
            return context.getUserService().findUserById(patientId).getName();
        } catch (RuntimeException ex) {
            return "#" + patientId;
        }
    }

    /** Resolves a doctor display name safely for Patient or Admin sessions without failing auth. */
    public String resolveDoctorNameForPatient(int doctorId) {
        try {
            return context.getAppointmentService().searchDoctors("").stream()
                    .filter(d -> d.getId() == doctorId)
                    .map(Doctor::getName)
                    .findFirst()
                    .orElse("#" + doctorId);
        } catch (RuntimeException ex) {
            return "#" + doctorId;
        }
    }

    public List<Doctor> getAvailableDoctors() {
        try {
            return context.getAppointmentService().searchDoctors("");
        } catch (RuntimeException ex) {
            return List.of();
        }
    }

    /** Resolves a pharmacy display name safely by ID. */
    public String resolvePharmacyName(int pharmacyId) {
        try {
            return context.getPharmacyService().getPharmacyById(pharmacyId).getName();
        } catch (RuntimeException ex) {
            return "#" + pharmacyId;
        }
    }

    /** Resolves a medicine display name safely by ID. */
    public String resolveMedicineName(int medicineId) {
        try {
            return context.getMedicineService().getMedicineDetails(medicineId).getName();
        } catch (RuntimeException ex) {
            return "#" + medicineId;
        }
    }

    /** Computes derived ACTIVE / EXPIRED status for a prescription via {@link com.pharmaguide360.services.PrescriptionService}. */
    public String resolvePrescriptionStatus(Prescription prescription) {
        return context.getPrescriptionService().getPrescriptionStatus(prescription);
    }

    /** Returns the most recent administrative audit entries in reverse chronological order. */
    public List<AuditEntry> loadRecentAuditEntries(int limit) {
        User current = context.getSessionContext().getCurrentUser();
        if (current == null || current.getRole() != UserRole.ADMIN) {
            throw new UnauthorizedException("Administrator role required.");
        }
        int cap = Math.max(1, limit);
        return context.getAuditService().getAuditEntries().stream()
                .limit(cap)
                .toList();
    }

    public AdminDashboardData loadAdminDashboard(String userSearchKeyword) {
        User current = context.getSessionContext().getCurrentUser();
        if (current == null || current.getRole() != UserRole.ADMIN) {
            throw new UnauthorizedException("Administrator role required.");
        }
        List<User> users = userSearchKeyword == null || userSearchKeyword.isBlank()
                ? context.getUserService().getAllUsers()
                : context.getUserService().searchUsers(userSearchKeyword);
        int appointmentCount = context.getAppointmentService().getAllAppointments().size();
        int medicineCount = context.getMedicineService().getAllMedicines().size();
        List<Pharmacy> pharmacies = context.getPharmacyService().getAllPharmacies();
        int orderCount = context.getPharmacyService().getAllOrders().size();

        List<LowStockRow> lowStock = new ArrayList<>();
        for (Pharmacy pharmacy : pharmacies) {
            for (InventoryItem item : context.getPharmacyService().getLowStockItems(pharmacy.getPharmacyId())) {
                String medName = "#" + item.getMedicineId();
                try {
                    medName = context.getMedicineService().getMedicineDetails(item.getMedicineId()).getName();
                } catch (RuntimeException ignored) {
                    // Fallback to medicine id if removed from catalog.
                }
                lowStock.add(new LowStockRow(
                        pharmacy.getPharmacyId(),
                        pharmacy.getName(),
                        item.getMedicineId(),
                        medName,
                        item.getQuantity(),
                        item.getMinimumStock()
                ));
            }
        }
        return new AdminDashboardData(
                users,
                appointmentCount,
                medicineCount,
                pharmacies.size(),
                orderCount,
                lowStock
        );
    }

    public AnalyticsSnapshot loadAdminExtendedStats() {
        return context.getAdminAnalyticsService().computeSnapshot(null, null);
    }

    public Appointment confirmAppointment(int appointmentId) {
        Appointment updated = context.getAppointmentService().confirmAppointment(appointmentId);
        persist();
        return updated;
    }

    public Appointment completeAppointment(int appointmentId) {
        Appointment updated = context.getAppointmentService().completeAppointment(appointmentId);
        persist();
        return updated;
    }

    public void updateCurrentUserProfile(String name, String phone, String address,
                                         String specialization, String feeText) {
        User current = context.getSessionContext().getCurrentUser();
        if (current == null) {
            throw new UnauthorizedException("Authentication required.");
        }
        String validName = InputValidator.requireNonBlank(context.tr("auth.name"), name);
        String validPhone = InputValidator.requireValidPhone(
                InputValidator.requireNonBlank(context.tr("auth.phone"), phone));
        if (current instanceof Patient) {
            String validAddress = InputValidator.requireNonBlank(context.tr("auth.address"), address);
            context.getUserService().updatePatientProfile(current.getId(), validName, validPhone, validAddress);
        } else if (current instanceof Doctor) {
            String validSpec = InputValidator.requireNonBlank(
                    context.tr("profile.specialization"), specialization);
            String validFeeText = InputValidator.requireNonBlank(context.tr("profile.fee"), feeText);
            BigDecimal fee = InputValidator.parseMoney(context.tr("profile.fee"), validFeeText);
            context.getUserService().updateDoctorProfile(current.getId(), validName, validPhone, validSpec, fee);
        } else {
            context.getUserService().updateUserProfile(current.getId(), validName, validPhone);
        }
        persist();
    }

    public void changeCurrentUserPassword(String currentPassword, String newPassword, String confirmPassword) {
        User current = context.getSessionContext().getCurrentUser();
        if (current == null) {
            throw new UnauthorizedException("Authentication required.");
        }
        if (newPassword == null || !newPassword.equals(confirmPassword)) {
            throw new ValidationException(context.tr("auth.passwordMismatch"));
        }
        context.getUserService().changePassword(current.getId(), currentPassword, newPassword);
        persist();
    }

    private void persist() {
        try {
            context.save();
        } catch (IOException e) {
            throw new ValidationException("Failed to save data: " + e.getMessage());
        }
    }
}
