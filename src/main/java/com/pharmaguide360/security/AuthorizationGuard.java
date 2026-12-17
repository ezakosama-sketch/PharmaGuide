package com.pharmaguide360.security;

import com.pharmaguide360.appointments.Appointment;
import com.pharmaguide360.exceptions.UnauthorizedException;
import com.pharmaguide360.pharmacy.Order;
import com.pharmaguide360.prescriptions.Prescription;
import com.pharmaguide360.storage.Database;
import com.pharmaguide360.users.User;
import com.pharmaguide360.users.UserRole;
import java.util.EnumSet;
import java.util.Set;

/**
 * Enforces authentication, role-based access control, and resource ownership rules
 * inside the service layer when a {@link SessionContext} is configured.
 */
public class AuthorizationGuard {
    private final Database db;
    private final SessionContext session;
    private final boolean enforced;

    private AuthorizationGuard(Database db, SessionContext session, boolean enforced) {
        this.db = db;
        this.session = session;
        this.enforced = enforced;
    }

    /** Creates an active guard backed by the given session context. */
    public static AuthorizationGuard enforced(Database db, SessionContext session) {
        if (db == null || session == null) {
            throw new IllegalArgumentException("Database and SessionContext are required.");
        }
        return new AuthorizationGuard(db, session, true);
    }

    /**
     * Creates an unenforced guard for legacy no-session service constructors used by
     * single-service unit tests that do not initialize a session.
     */
    public static AuthorizationGuard unenforced(Database db) {
        return new AuthorizationGuard(db, null, false);
    }

    public boolean isEnforced() {
        return enforced;
    }

    /** Requires an active, authenticated user and returns it. */
    public User requireAuthenticated() {
        if (!enforced) {
            return null;
        }
        User user = session.getCurrentUser();
        if (user == null || !user.isActive()) {
            throw new UnauthorizedException("Authentication is required to perform this action.");
        }
        return user;
    }

    /** Requires the authenticated user to hold one of the permitted roles. */
    public User requireRole(UserRole first, UserRole... rest) {
        if (!enforced) {
            return null;
        }
        User user = requireAuthenticated();
        Set<UserRole> allowed = EnumSet.of(first, rest);
        if (!allowed.contains(user.getRole())) {
            throw new UnauthorizedException("Access denied for role " + user.getRole() + ".");
        }
        return user;
    }

    /** Requires either the target user themselves or one of the permitted administrative roles. */
    public User requireSelfOrRoles(int targetUserId, UserRole... allowedRoles) {
        if (!enforced) {
            return null;
        }
        User user = requireAuthenticated();
        if (user.getId() == targetUserId) {
            return user;
        }
        Set<UserRole> allowed = allowedRoles.length == 0
                ? EnumSet.noneOf(UserRole.class)
                : EnumSet.of(allowedRoles[0], allowedRoles);
        if (!allowed.contains(user.getRole())) {
            throw new UnauthorizedException("Access denied: you cannot access another user's resource.");
        }
        return user;
    }

    /** Verifies whether the given doctor has at least one appointment with the given patient. */
    public boolean hasDoctorPatientRelationship(int doctorId, int patientId) {
        return db.getAppointments().values().stream()
                .anyMatch(a -> a.getDoctorId() == doctorId && a.getPatientId() == patientId);
    }

    /**
     * Requires the caller to be the patient themselves, an authorized doctor who has an
     * appointment with the patient, or (when permitted) an administrator.
     */
    public User requirePatientDataAccess(int patientId, boolean allowAdmin) {
        if (!enforced) {
            return null;
        }
        User user = requireAuthenticated();
        if (user.getRole() == UserRole.PATIENT && user.getId() == patientId) {
            return user;
        }
        if (user.getRole() == UserRole.DOCTOR && hasDoctorPatientRelationship(user.getId(), patientId)) {
            return user;
        }
        if (allowAdmin && user.getRole() == UserRole.ADMIN) {
            return user;
        }
        throw new UnauthorizedException("Access denied: you are not authorized to access patient "
                + patientId + "'s records.");
    }

    /** Requires the caller to be a doctor who has an appointment relationship with the patient. */
    public User requireAuthorizedDoctorForPatient(int doctorId, int patientId) {
        if (!enforced) {
            return null;
        }
        User user = requireRole(UserRole.DOCTOR);
        if (user.getId() != doctorId) {
            throw new UnauthorizedException("Access denied: doctors can only act under their own account.");
        }
        if (!hasDoctorPatientRelationship(doctorId, patientId)) {
            throw new UnauthorizedException("Access denied: patient " + patientId
                    + " has no appointment with you.");
        }
        return user;
    }

    /** Requires the caller to be the patient or doctor on the appointment, or an admin. */
    public User requireAppointmentParticipantOrAdmin(Appointment appointment) {
        if (!enforced) {
            return null;
        }
        User user = requireAuthenticated();
        if (user.getRole() == UserRole.ADMIN) {
            return user;
        }
        if (user.getRole() == UserRole.PATIENT && appointment.getPatientId() == user.getId()) {
            return user;
        }
        if (user.getRole() == UserRole.DOCTOR && appointment.getDoctorId() == user.getId()) {
            return user;
        }
        throw new UnauthorizedException("Access denied: you are not a participant of appointment "
                + appointment.getAppointmentId() + ".");
    }

    /** Requires the caller to be the owning patient or an administrator. */
    public User requireOrderOwnerOrAdmin(Order order) {
        if (!enforced) {
            return null;
        }
        User user = requireAuthenticated();
        if (user.getRole() == UserRole.ADMIN) {
            return user;
        }
        if (user.getRole() == UserRole.PATIENT && order.getPatientId() == user.getId()) {
            return user;
        }
        throw new UnauthorizedException("Access denied: order " + order.getOrderId() + " belongs to another user.");
    }

    /** Requires the caller to be the owning patient, prescribing/treating doctor, or admin. */
    public User requirePrescriptionAccess(Prescription prescription, boolean allowAdmin) {
        if (!enforced) {
            return null;
        }
        User user = requireAuthenticated();
        if (user.getRole() == UserRole.PATIENT && prescription.getPatientId() == user.getId()) {
            return user;
        }
        if (user.getRole() == UserRole.DOCTOR && (prescription.getDoctorId() == user.getId()
                || hasDoctorPatientRelationship(user.getId(), prescription.getPatientId()))) {
            return user;
        }
        if (allowAdmin && user.getRole() == UserRole.ADMIN) {
            return user;
        }
        throw new UnauthorizedException("Access denied: you are not authorized to access prescription "
                + prescription.getPrescriptionId() + ".");
    }
}
