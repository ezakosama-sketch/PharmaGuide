package com.pharmaguide360.services;

import com.pharmaguide360.exceptions.UnauthorizedException;
import com.pharmaguide360.exceptions.UserNotFoundException;
import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.medical.MedicalHistory;
import com.pharmaguide360.security.AuthorizationGuard;
import com.pharmaguide360.security.SessionContext;
import com.pharmaguide360.storage.Database;
import com.pharmaguide360.users.Admin;
import com.pharmaguide360.users.Doctor;
import com.pharmaguide360.users.Patient;
import com.pharmaguide360.users.User;
import com.pharmaguide360.users.UserRole;
import com.pharmaguide360.utilities.InputValidator;
import com.pharmaguide360.utilities.PasswordUtil;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Registration, authentication and account management. Passwords are hashed with PBKDF2
 * before they are stored; plaintext passwords are never kept.
 */
public class UserService {
    private final Database db;
    private final SessionContext session;
    private final AuthorizationGuard guard;
    private final AuditService audit;

    public UserService(Database db) {
        this.db = db;
        this.session = new SessionContext();
        this.guard = AuthorizationGuard.unenforced(db);
        this.audit = new AuditService(db);
    }

    public UserService(Database db, SessionContext session) {
        this.db = db;
        this.session = session;
        this.guard = AuthorizationGuard.enforced(db, session);
        this.audit = new AuditService(db, session);
    }

    private boolean emailExists(String normalizedEmail) {
        return db.getUsers().values().stream().anyMatch(u -> u.getEmail().equals(normalizedEmail));
    }

    /** Validates the shared registration fields and returns {normalizedEmail, salt, hash}. */
    private String[] prepareCredentials(String email, String password) {
        String normalized = InputValidator.requireValidEmail(email);
        if (emailExists(normalized)) {
            throw new ValidationException("An account with the email " + normalized + " already exists.");
        }
        InputValidator.requireValidPassword(password);
        String salt = PasswordUtil.generateSalt();
        return new String[] {normalized, salt, PasswordUtil.hashPassword(password, salt)};
    }

    public Patient registerPatient(String name, String email, String password, String phone,
                                   LocalDate dateOfBirth, String gender, String address) {
        String[] c = prepareCredentials(email, password);
        Patient patient = new Patient(db.getIdGenerator().nextId("user"), name, c[0], phone, c[2], c[1],
                dateOfBirth, gender, address);
        db.getUsers().put(patient.getId(), patient);
        db.getMedicalHistories().put(patient.getId(),
                new MedicalHistory(db.getIdGenerator().nextId("history"), patient.getId()));
        audit.record("USER_REGISTER_PATIENT", "User", patient.getId(),
                "Registered patient " + patient.getEmail(), true);
        return patient;
    }

    public Doctor registerDoctor(String name, String email, String password, String phone,
                                 String specialization, int experienceYears, BigDecimal consultationFee) {
        guard.requireRole(UserRole.ADMIN);
        String[] c = prepareCredentials(email, password);
        Doctor doctor = new Doctor(db.getIdGenerator().nextId("user"), name, c[0], phone, c[2], c[1],
                specialization, experienceYears, consultationFee);
        db.getUsers().put(doctor.getId(), doctor);
        audit.record("USER_REGISTER_DOCTOR", "User", doctor.getId(),
                "Registered doctor " + doctor.getEmail() + " (" + doctor.getSpecialization() + ")", true);
        return doctor;
    }

    public Admin registerAdmin(String name, String email, String password, String phone, String adminLevel) {
        guard.requireRole(UserRole.ADMIN);
        String[] c = prepareCredentials(email, password);
        Admin admin = new Admin(db.getIdGenerator().nextId("user"), name, c[0], phone, c[2], c[1], adminLevel);
        db.getUsers().put(admin.getId(), admin);
        audit.record("USER_REGISTER_ADMIN", "User", admin.getId(),
                "Registered administrator " + admin.getEmail(), true);
        return admin;
    }

    /**
     * Verifies the credentials and starts a session. The same generic message is used for an unknown
     * e-mail and a wrong password so that attackers cannot find out which e-mails exist.
     */
    public User login(String email, String password) {
        if (!InputValidator.isValidEmail(email) || password == null) {
            throw new ValidationException("Invalid email or password.");
        }
        String normalized = email.trim().toLowerCase();
        User user = db.getUsers().values().stream()
                .filter(u -> u.getEmail().equals(normalized)).findFirst().orElse(null);
        if (user == null || !user.checkPassword(password)) {
            throw new ValidationException("Invalid email or password.");
        }
        if (!user.isActive()) {
            throw new ValidationException("This account has been deactivated.");
        }
        session.setCurrentUser(user);
        return user;
    }

    public void logout() {
        session.clear();
    }

    public User getCurrentUser() {
        return session.getCurrentUser();
    }

    public User findUserByEmail(String email) {
        String normalized = email == null ? "" : email.trim().toLowerCase();
        if (guard.isEnforced()) {
            User caller = guard.requireAuthenticated();
            if (caller.getRole() != UserRole.ADMIN && !caller.getEmail().equals(normalized)) {
                throw new UnauthorizedException("Access denied: you can only look up your own email.");
            }
        }
        return db.getUsers().values().stream().filter(u -> u.getEmail().equals(normalized)).findFirst()
                .orElseThrow(() -> new UserNotFoundException("No user with email: " + email));
    }

    public User findUserById(int id) {
        if (guard.isEnforced()) {
            User caller = guard.requireAuthenticated();
            if (caller.getId() != id && caller.getRole() != UserRole.ADMIN) {
                if (caller.getRole() == UserRole.DOCTOR
                        && guard.hasDoctorPatientRelationship(caller.getId(), id)) {
                    // Authorized treating doctor viewing their patient.
                } else {
                    throw new UnauthorizedException("Access denied: you cannot view user " + id + ".");
                }
            }
        }
        User user = db.getUsers().get(id);
        if (user == null) {
            throw new UserNotFoundException(id);
        }
        return user;
    }

    /** Updates name and phone of any user. Null or blank values keep the current data. */
    public User updateUserProfile(int userId, String name, String phone) {
        guard.requireSelfOrRoles(userId, UserRole.ADMIN);
        User user = findUserById(userId);
        if (name != null && !name.isBlank()) {
            user.setName(name);
        }
        if (phone != null && !phone.isBlank()) {
            user.setPhone(phone);
        }
        audit.record("USER_PROFILE_UPDATE", "User", userId, "Updated basic profile for " + user.getEmail(), true);
        return user;
    }

    public Patient updatePatientProfile(int patientId, String name, String phone, String address) {
        guard.requireSelfOrRoles(patientId, UserRole.ADMIN);
        User user = findUserById(patientId);
        if (!(user instanceof Patient)) {
            throw new ValidationException("User " + patientId + " is not a patient.");
        }
        Patient patient = (Patient) user;
        patient.updateProfile(name, phone, address);
        audit.record("PATIENT_PROFILE_UPDATE", "Patient", patientId, "Updated patient profile " + patient.getEmail(), true);
        return patient;
    }

    public Doctor updateDoctorProfile(int doctorId, String name, String phone, String specialization,
                                      BigDecimal fee) {
        guard.requireSelfOrRoles(doctorId, UserRole.ADMIN);
        User user = findUserById(doctorId);
        if (!(user instanceof Doctor)) {
            throw new ValidationException("User " + doctorId + " is not a doctor.");
        }
        Doctor doctor = (Doctor) user;
        if (name != null && !name.isBlank()) {
            doctor.setName(name);
        }
        if (phone != null && !phone.isBlank()) {
            doctor.setPhone(phone);
        }
        if (specialization != null && !specialization.isBlank()) {
            doctor.setSpecialization(specialization);
        }
        if (fee != null) {
            doctor.setConsultationFee(fee);
        }
        audit.record("DOCTOR_PROFILE_UPDATE", "Doctor", doctorId,
                "Updated doctor profile " + doctor.getEmail() + " (" + doctor.getSpecialization() + ")", true);
        return doctor;
    }

    /** Changes the password for the given user after verifying their current password. */
    public void changePassword(int userId, String currentPassword, String newPassword) {
        guard.requireSelfOrRoles(userId);
        User user = findUserById(userId);
        if (currentPassword == null || !user.checkPassword(currentPassword)) {
            throw new ValidationException("Current password is incorrect.");
        }
        InputValidator.requireValidPassword(newPassword);
        if (user.checkPassword(newPassword)) {
            throw new ValidationException("New password must be different from the current password.");
        }
        String newSalt = PasswordUtil.generateSalt();
        String newHash = PasswordUtil.hashPassword(newPassword, newSalt);
        user.setCredentials(newHash, newSalt);
        audit.record("PASSWORD_CHANGE", "User", userId,
                "Password changed for user #" + userId, true);
    }

    /** Resets a forgotten password after verifying the registered email and phone of an active account. */
    public void resetPasswordWithVerification(String email, String phone, String newPassword) {
        if (!InputValidator.isValidEmail(email) || !InputValidator.isValidPhone(phone)) {
            throw new ValidationException("Unable to verify account details.");
        }
        String normalizedEmail = email.trim().toLowerCase();
        String normalizedPhone = InputValidator.requireValidPhone(phone);
        User user = db.getUsers().values().stream()
                .filter(u -> u.getEmail().equals(normalizedEmail) && u.getPhone().equals(normalizedPhone))
                .findFirst()
                .orElse(null);
        if (user == null || !user.isActive()) {
            throw new ValidationException("Unable to verify account details.");
        }
        InputValidator.requireValidPassword(newPassword);
        String newSalt = PasswordUtil.generateSalt();
        String newHash = PasswordUtil.hashPassword(newPassword, newSalt);
        user.setCredentials(newHash, newSalt);
        audit.record("PASSWORD_RESET", "User", user.getId(),
                "Verified password reset completed for user #" + user.getId(), true);
    }

    public void deactivateUser(int userId) {
        guard.requireRole(UserRole.ADMIN);
        User user = findUserById(userId);
        User activeSessionUser = session.getCurrentUser();
        if (activeSessionUser != null && activeSessionUser.getId() == userId) {
            audit.record("USER_DEACTIVATE_FAILED", "User", userId,
                    "Blocked self-deactivation for " + user.getEmail(), false);
            throw new ValidationException("Administrators cannot deactivate their own active account.");
        }
        if (user.getRole() == UserRole.ADMIN && user.isActive()) {
            long activeAdminCount = db.getUsers().values().stream()
                    .filter(u -> u.getRole() == UserRole.ADMIN && u.isActive())
                    .count();
            if (activeAdminCount <= 1) {
                audit.record("USER_DEACTIVATE_FAILED", "User", userId,
                        "Blocked deactivation of last active administrator " + user.getEmail(), false);
                throw new ValidationException("Cannot deactivate the last active administrator account.");
            }
        }
        user.setActive(false);
        audit.record("USER_DEACTIVATE", "User", userId, "Deactivated account " + user.getEmail(), true);
    }

    /** Reactivates a previously deactivated user account (administrator operation). */
    public void reactivateUser(int userId) {
        guard.requireRole(UserRole.ADMIN);
        User user = findUserById(userId);
        user.setActive(true);
        audit.record("USER_REACTIVATE", "User", userId, "Reactivated account " + user.getEmail(), true);
    }

    public List<User> getAllUsers() {
        guard.requireRole(UserRole.ADMIN);
        return new ArrayList<>(db.getUsers().values());
    }

    public List<User> getUsersByRole(UserRole role) {
        guard.requireRole(UserRole.ADMIN);
        List<User> result = new ArrayList<>();
        for (User u : db.getUsers().values()) {
            if (u.getRole() == role) {
                result.add(u);
            }
        }
        return result;
    }

    /** Case-insensitive search in name and e-mail; a blank keyword returns everybody. */
    public List<User> searchUsers(String keyword) {
        guard.requireRole(UserRole.ADMIN);
        String needle = keyword == null ? "" : keyword.trim().toLowerCase();
        List<User> result = new ArrayList<>();
        for (User u : db.getUsers().values()) {
            if (needle.isEmpty() || u.getName().toLowerCase().contains(needle)
                    || u.getEmail().contains(needle)) {
                result.add(u);
            }
        }
        return result;
    }
}
