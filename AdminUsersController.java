package com.pharmaguide360.gui.controllers;

import com.pharmaguide360.exceptions.UnauthorizedException;
import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.users.Admin;
import com.pharmaguide360.users.Doctor;
import com.pharmaguide360.users.Patient;
import com.pharmaguide360.users.User;
import com.pharmaguide360.users.UserRole;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Coordinates administrator user management operations strictly through {@link com.pharmaguide360.services.UserService}.
 */
public class AdminUsersController {
    private final AppContext context;

    public AdminUsersController(AppContext context) {
        this.context = context;
    }

    public Admin requireCurrentAdmin() {
        User current = context.getSessionContext().getCurrentUser();
        if (!(current instanceof Admin admin) || current.getRole() != UserRole.ADMIN) {
            throw new UnauthorizedException("Administrator role required.");
        }
        return admin;
    }

    public List<User> searchUsers(String keyword, UserRole roleFilter, Boolean activeFilter) {
        requireCurrentAdmin();
        String needle = keyword == null ? "" : keyword.trim().toLowerCase();
        return context.getUserService().getAllUsers().stream()
                .filter(u -> roleFilter == null || u.getRole() == roleFilter)
                .filter(u -> activeFilter == null || u.isActive() == activeFilter)
                .filter(u -> needle.isEmpty()
                        || u.getName().toLowerCase().contains(needle)
                        || u.getEmail().toLowerCase().contains(needle)
                        || u.getPhone().toLowerCase().contains(needle)
                        || u.getRole().name().toLowerCase().contains(needle)
                        || String.valueOf(u.getId()).equals(needle))
                .toList();
    }

    public Patient registerPatient(String name, String email, String password, String phone,
                                   LocalDate dateOfBirth, String gender, String address) {
        requireCurrentAdmin();
        Patient created = context.getUserService().registerPatient(
                name, email, password, phone, dateOfBirth, gender, address);
        persist();
        return created;
    }

    public Doctor registerDoctor(String name, String email, String password, String phone,
                                 String specialization, int experienceYears, BigDecimal fee) {
        requireCurrentAdmin();
        Doctor created = context.getUserService().registerDoctor(
                name, email, password, phone, specialization, experienceYears, fee);
        persist();
        return created;
    }

    public User updateUserProfile(int userId, String name, String phone) {
        requireCurrentAdmin();
        User updated = context.getUserService().updateUserProfile(userId, name, phone);
        persist();
        return updated;
    }

    public void setUserActive(int userId, boolean active) {
        requireCurrentAdmin();
        if (active) {
            context.getUserService().reactivateUser(userId);
        } else {
            context.getUserService().deactivateUser(userId);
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
