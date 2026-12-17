package com.pharmaguide360.users;

import com.pharmaguide360.utilities.InputValidator;
import com.pharmaguide360.utilities.PasswordUtil;
import java.io.Serializable;

/**
 * Abstract parent of all accounts. Only the salted PBKDF2 hash of the password is stored.
 */
public abstract class User implements Serializable {
    private static final long serialVersionUID = 1L;

    private final int id;
    private String name;
    private String email;
    private String passwordHash;
    private String passwordSalt;
    private String phone;
    private boolean active;

    protected User(int id, String name, String email, String phone, String passwordHash,
                   String passwordSalt) {
        this.id = id;
        this.name = InputValidator.requireNonBlank("Name", name);
        this.email = InputValidator.requireValidEmail(email);
        this.phone = InputValidator.requireValidPhone(phone);
        this.passwordHash = InputValidator.requireNonBlank("Password hash", passwordHash);
        this.passwordSalt = InputValidator.requireNonBlank("Password salt", passwordSalt);
        this.active = true;
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = InputValidator.requireNonBlank("Name", name);
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = InputValidator.requireValidEmail(email);
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getPasswordSalt() {
        return passwordSalt;
    }

    /** Replaces the stored credentials; both values must already be hashed/salted. */
    public void setCredentials(String passwordHash, String passwordSalt) {
        this.passwordHash = InputValidator.requireNonBlank("Password hash", passwordHash);
        this.passwordSalt = InputValidator.requireNonBlank("Password salt", passwordSalt);
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = InputValidator.requireValidPhone(phone);
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    /** Checks a plaintext password against the stored salted hash. */
    public boolean checkPassword(String plainPassword) {
        return PasswordUtil.verifyPassword(plainPassword, passwordSalt, passwordHash);
    }

    /** Text describing the user; every subclass adds its own details. */
    public abstract String displayInfo();

    /** The role of this account. */
    public abstract UserRole getRole();

    /** Common lines shared by all subclasses. */
    protected String baseInfo() {
        return "ID: " + id + System.lineSeparator()
                + "Name: " + name + System.lineSeparator()
                + "Role: " + getRole() + System.lineSeparator()
                + "Email: " + email + System.lineSeparator()
                + "Phone: " + phone + System.lineSeparator()
                + "Active: " + (active ? "yes" : "no");
    }

    @Override
    public String toString() {
        return getRole() + "#" + id + " " + name;
    }
}
