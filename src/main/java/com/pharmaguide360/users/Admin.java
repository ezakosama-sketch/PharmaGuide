package com.pharmaguide360.users;

import com.pharmaguide360.exceptions.UserNotFoundException;
import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.services.UserService;
import com.pharmaguide360.utilities.InputValidator;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * An administrator account. Administrative operations are delegated to {@link UserService}.
 */
public class Admin extends User {
    private static final long serialVersionUID = 1L;

    private String adminLevel;

    public Admin(int id, String name, String email, String phone, String passwordHash,
                 String passwordSalt, String adminLevel) {
        super(id, name, email, phone, passwordHash, passwordSalt);
        this.adminLevel = InputValidator.requireNonBlank("Admin level", adminLevel);
    }

    public String getAdminLevel() {
        return adminLevel;
    }

    public void setAdminLevel(String adminLevel) {
        this.adminLevel = InputValidator.requireNonBlank("Admin level", adminLevel);
    }

    @Override
    public String displayInfo() {
        return baseInfo() + System.lineSeparator() + "Admin level: " + adminLevel;
    }

    @Override
    public UserRole getRole() {
        return UserRole.ADMIN;
    }

    /** Creates a new doctor account. */
    public Doctor addDoctor(UserService service, String name, String email, String password,
                            String phone, String specialization, int experienceYears,
                            BigDecimal consultationFee) {
        return service.registerDoctor(name, email, password, phone, specialization,
                experienceYears, consultationFee);
    }

    /**
     * "Removes" a doctor by deactivating the account, so old appointments and prescriptions
     * keep valid references.
     */
    public void removeDoctor(UserService service, int doctorId) {
        User user = service.findUserById(doctorId);
        if (!(user instanceof Doctor)) {
            throw new ValidationException("User " + doctorId + " is not a doctor.");
        }
        service.deactivateUser(doctorId);
    }

    /** Returns all users so the administrator can review them. */
    public List<User> manageUsers(UserService service) {
        return service.getAllUsers();
    }

    /** Formats system statistics (entity name to count). */
    public String viewSystemReports(Map<String, Integer> statistics) {
        if (statistics == null) {
            throw new UserNotFoundException("No statistics available.");
        }
        StringBuilder sb = new StringBuilder("System statistics").append(System.lineSeparator());
        for (Map.Entry<String, Integer> entry : statistics.entrySet()) {
            sb.append(" - ").append(entry.getKey()).append(": ").append(entry.getValue())
                    .append(System.lineSeparator());
        }
        return sb.toString().trim();
    }
}
