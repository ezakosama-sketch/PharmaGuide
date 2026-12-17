package com.pharmaguide360;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pharmaguide360.exceptions.UserNotFoundException;
import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.services.UserService;
import com.pharmaguide360.storage.Database;
import com.pharmaguide360.users.Admin;
import com.pharmaguide360.users.Doctor;
import com.pharmaguide360.users.Patient;
import com.pharmaguide360.users.User;
import com.pharmaguide360.users.UserRole;
import com.pharmaguide360.utilities.PasswordUtil;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class UserServiceTest {
    private Database db;
    private UserService service;

    @BeforeEach
    void setUp() {
        db = new Database();
        service = new UserService(db);
    }

    private Patient registerAlex() {
        return service.registerPatient("Alex", "alex@test.com", "Secret123", "+10000000001",
                LocalDate.of(1990, 1, 1), "Female", "1 Test Street");
    }

    @Test
    void registerPatientStoresUserWithHashedPassword() {
        Patient p = registerAlex();
        assertEquals(UserRole.PATIENT, p.getRole());
        assertNotEquals("Secret123", p.getPasswordHash());
        assertFalse(p.getPasswordHash().contains("Secret123"));
        assertTrue(p.checkPassword("Secret123"));
        assertNotNull(db.getMedicalHistories().get(p.getId()), "an empty medical history is created");
    }

    @Test
    void duplicateEmailIsRejectedIgnoringCase() {
        registerAlex();
        assertThrows(ValidationException.class, () -> service.registerPatient("Other", "ALEX@test.com",
                "Secret123", "+10000000002", LocalDate.of(1991, 1, 1), "Male", "2 Test Street"));
        assertEquals(1, service.getAllUsers().size());
    }

    @Test
    void invalidEmailPhoneAndPasswordAreRejected() {
        LocalDate dob = LocalDate.of(1990, 1, 1);
        assertThrows(ValidationException.class, () -> service.registerPatient("A", "not-an-email",
                "Secret123", "+10000000001", dob, "F", "x"));
        assertThrows(ValidationException.class, () -> service.registerPatient("A", "a@test.com",
                "Secret123", "12ab", dob, "F", "x"));
        assertThrows(ValidationException.class, () -> service.registerPatient("A", "a@test.com",
                "short1", "+10000000001", dob, "F", "x"));
        assertThrows(ValidationException.class, () -> service.registerPatient("A", "a@test.com",
                "onlyletters", "+10000000001", dob, "F", "x"));
        assertThrows(ValidationException.class, () -> service.registerPatient("A", "a@test.com",
                "Secret123", "+10000000001", LocalDate.now().plusDays(1), "F", "x"));
    }

    @Test
    void loginSucceedsWithCorrectCredentialsAndLogoutClearsSession() {
        Patient p = registerAlex();
        User user = service.login("  ALEX@test.com ", "Secret123");
        assertSame(p, user);
        assertSame(p, service.getCurrentUser());
        service.logout();
        assertNull(service.getCurrentUser());
    }

    @Test
    void loginFailsWithWrongPasswordOrUnknownEmail() {
        registerAlex();
        ValidationException wrong = assertThrows(ValidationException.class,
                () -> service.login("alex@test.com", "WrongPass1"));
        ValidationException unknown = assertThrows(ValidationException.class,
                () -> service.login("nobody@test.com", "Secret123"));
        assertEquals(wrong.getMessage(), unknown.getMessage(), "same message: no user enumeration");
        assertThrows(ValidationException.class, () -> service.login("alex@test.com", null));
    }

    @Test
    void inactiveAccountCannotLogin() {
        Patient p = registerAlex();
        service.deactivateUser(p.getId());
        assertFalse(p.isActive());
        assertThrows(ValidationException.class, () -> service.login("alex@test.com", "Secret123"));
    }

    @Test
    void passwordUtilHashesWithSaltAndVerifies() {
        String salt1 = PasswordUtil.generateSalt();
        String salt2 = PasswordUtil.generateSalt();
        assertNotEquals(salt1, salt2);
        String hash = PasswordUtil.hashPassword("Secret123", salt1);
        assertTrue(PasswordUtil.verifyPassword("Secret123", salt1, hash));
        assertFalse(PasswordUtil.verifyPassword("secret123", salt1, hash));
        assertNotEquals(hash, PasswordUtil.hashPassword("Secret123", salt2));
        assertFalse(PasswordUtil.verifyPassword(null, salt1, hash));
    }

    @Test
    void differentRolesCanBeRegisteredAndSearched() {
        Doctor d = service.registerDoctor("Dr. Who", "who@test.com", "Doctor123", "+10000000003",
                "Cardiology", 10, new BigDecimal("40"));
        Admin a = service.registerAdmin("Boss", "boss@test.com", "Admin1234", "+10000000004", "SUPER");
        registerAlex();
        assertEquals(UserRole.DOCTOR, d.getRole());
        assertEquals(UserRole.ADMIN, a.getRole());
        assertEquals(new BigDecimal("40.00"), d.getConsultationFee());
        assertEquals(3, service.getAllUsers().size());
        assertEquals(1, service.getUsersByRole(UserRole.DOCTOR).size());
        assertEquals(1, service.searchUsers("boss").size());
        assertEquals(3, service.searchUsers("").size());
    }

    @Test
    void findUsersThrowsWhenMissing() {
        Patient p = registerAlex();
        assertSame(p, service.findUserById(p.getId()));
        assertSame(p, service.findUserByEmail("alex@test.com"));
        assertThrows(UserNotFoundException.class, () -> service.findUserById(999));
        assertThrows(UserNotFoundException.class, () -> service.findUserByEmail("none@test.com"));
    }

    @Test
    void updateProfileChangesOnlyProvidedFields() {
        Patient p = registerAlex();
        service.updatePatientProfile(p.getId(), "Alexandra", "", "New Address 5");
        assertEquals("Alexandra", p.getName());
        assertEquals("+10000000001", p.getPhone());
        assertEquals("New Address 5", p.getAddress());
        assertThrows(ValidationException.class, () -> service.updateUserProfile(p.getId(), null, "abc"));
    }

    @Test
    void changePasswordVerifiesCurrentPasswordAndPreservesPbkdf2Hashing() {
        Patient p = registerAlex();
        String oldHash = p.getPasswordHash();
        String oldSalt = p.getPasswordSalt();

        assertThrows(ValidationException.class,
                () -> service.changePassword(p.getId(), "WrongPass1", "NewSecret1"));
        assertThrows(ValidationException.class,
                () -> service.changePassword(p.getId(), "Secret123", "short"));
        assertThrows(ValidationException.class,
                () -> service.changePassword(p.getId(), "Secret123", "Secret123"));

        service.changePassword(p.getId(), "Secret123", "NewSecret1");
        assertNotEquals(oldHash, p.getPasswordHash());
        assertNotEquals(oldSalt, p.getPasswordSalt());
        assertFalse(p.checkPassword("Secret123"));
        assertTrue(p.checkPassword("NewSecret1"));
        assertSame(p, service.login("alex@test.com", "NewSecret1"));
    }

    @Test
    void deactivatedUserCanBeReactivatedAndLoggedInAgain() {
        Patient p = registerAlex();
        service.deactivateUser(p.getId());
        assertFalse(p.isActive());
        assertThrows(ValidationException.class, () -> service.login("alex@test.com", "Secret123"));

        service.reactivateUser(p.getId());
        assertTrue(p.isActive());
        assertSame(p, service.login("alex@test.com", "Secret123"));
    }

    @Test
    void tightenedEmailAndPhoneValidationRejectsMalformedInputs() {
        LocalDate dob = LocalDate.of(1990, 1, 1);
        assertThrows(ValidationException.class, () -> service.registerPatient("A", "a..b@test.com",
                "Secret123", "+10000000001", dob, "F", "x"));
        assertThrows(ValidationException.class, () -> service.registerPatient("A", ".alex@test.com",
                "Secret123", "+10000000001", dob, "F", "x"));
        assertThrows(ValidationException.class, () -> service.registerPatient("A", "alex@-test.com",
                "Secret123", "+10000000001", dob, "F", "x"));
        assertThrows(ValidationException.class, () -> service.registerPatient("A", "alex@test.com",
                "Secret123", "00000000", dob, "F", "x"));
        assertThrows(ValidationException.class, () -> service.registerPatient("A", "alex@test.com",
                "Secret123", "+()1234567", dob, "F", "x"));
    }

    @Test
    void resetPasswordWithVerificationRequiresMatchingEmailPhoneAndActiveAccount() {
        Patient p = registerAlex();
        ValidationException badPhone = assertThrows(ValidationException.class,
                () -> service.resetPasswordWithVerification("alex@test.com", "+19999999999", "NewSecret1"));
        ValidationException badEmail = assertThrows(ValidationException.class,
                () -> service.resetPasswordWithVerification("nobody@test.com", "+10000000001", "NewSecret1"));
        assertEquals(badPhone.getMessage(), badEmail.getMessage(), "generic message prevents enumeration");

        service.resetPasswordWithVerification("  ALEX@test.com ", "+1 (000) 000-0001", "ResetPass9");
        assertTrue(p.checkPassword("ResetPass9"));
        assertFalse(p.checkPassword("Secret123"));

        service.deactivateUser(p.getId());
        assertThrows(ValidationException.class,
                () -> service.resetPasswordWithVerification("alex@test.com", "+10000000001", "Another12"));
    }
}
