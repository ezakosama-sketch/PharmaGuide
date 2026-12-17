package com.pharmaguide360.gui.controllers;

import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.users.Patient;
import com.pharmaguide360.users.User;
import java.io.IOException;
import java.time.LocalDate;

/**
 * Coordinates authentication, patient registration, and verified password reset through {@link com.pharmaguide360.services.UserService}.
 */
public class AuthController {
    private final AppContext context;

    public AuthController(AppContext context) {
        this.context = context;
    }

    public User login(String email, String password) {
        if (email == null || email.isBlank() || password == null || password.isEmpty()) {
            throw new ValidationException(context.tr("auth.requiredFields"));
        }
        return context.getUserService().login(email, password);
    }

    public Patient registerPatient(String name, String email, String password, String phone,
                                   LocalDate dateOfBirth, String gender, String address) {
        Patient patient = context.getUserService().registerPatient(
                name, email, password, phone, dateOfBirth, gender, address);
        persist();
        return patient;
    }

    public void resetForgottenPassword(String email, String phone, String newPassword, String confirmPassword) {
        if (newPassword == null || !newPassword.equals(confirmPassword)) {
            throw new ValidationException(context.tr("auth.passwordMismatch"));
        }
        context.getUserService().resetPasswordWithVerification(email, phone, newPassword);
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
