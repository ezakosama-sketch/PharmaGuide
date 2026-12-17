package com.pharmaguide360;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pharmaguide360.appointments.Appointment;
import com.pharmaguide360.appointments.AppointmentStatus;
import com.pharmaguide360.exceptions.AppointmentConflictException;
import com.pharmaguide360.exceptions.UnauthorizedException;
import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.gui.controllers.AuthController;
import com.pharmaguide360.gui.controllers.DashboardController;
import com.pharmaguide360.gui.controllers.PatientAppointmentsController;
import com.pharmaguide360.gui.controllers.PatientMedicinesController;
import com.pharmaguide360.gui.controllers.PatientMedicinesController.SearchMode;
import com.pharmaguide360.gui.navigation.NavigationManager;
import com.pharmaguide360.gui.navigation.ScreenId;
import com.pharmaguide360.gui.views.MainShellView;
import com.pharmaguide360.gui.views.PatientAppointmentsView;
import com.pharmaguide360.gui.views.PatientMedicinesView;
import com.pharmaguide360.gui.views.ProfileView;
import com.pharmaguide360.intelligence.AlertCategory;
import com.pharmaguide360.intelligence.SafetyAlert;
import com.pharmaguide360.intelligence.SafetyReport;
import com.pharmaguide360.medicines.Medicine;
import com.pharmaguide360.storage.SampleData;
import com.pharmaguide360.users.Doctor;
import com.pharmaguide360.users.Patient;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import javafx.scene.control.Label;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class Phase4ATest {
    @TempDir
    Path tempDir;

    private static LocalDate nextWorkingDay(LocalDate start) {
        LocalDate d = start;
        while (d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY) {
            d = d.plusDays(1);
        }
        return d;
    }

    @Test
    void appContextRestartPreservesRegistrationProfileUpdateAndPasswordChange() {
        Path dataFile = tempDir.resolve("restart-test.dat");
        AppContext firstSession = AppContext.initialize(dataFile);
        AuthController auth1 = new AuthController(firstSession);
        DashboardController dash1 = new DashboardController(firstSession);

        Patient registered = auth1.registerPatient("Lina Restart", "lina@test.com", "LinaPass1",
                "+10000000222", LocalDate.of(1993, 7, 12), "Female", "12 Initial St");
        auth1.login("lina@test.com", "LinaPass1");
        dash1.updateCurrentUserProfile("Lina Updated", "+10000000333", "45 Restart Ave", null, null);
        dash1.changeCurrentUserPassword("LinaPass1", "LinaNewPass2", "LinaNewPass2");
        firstSession.getUserService().logout();

        // Simulate full application restart with a brand new AppContext reading from disk.
        AppContext restarted = AppContext.initialize(dataFile);
        AuthController auth2 = new AuthController(restarted);
        assertThrows(ValidationException.class, () -> auth2.login("lina@test.com", "LinaPass1"));
        Patient reloaded = (Patient) auth2.login("lina@test.com", "LinaNewPass2");
        assertEquals(registered.getId(), reloaded.getId());
        assertEquals("Lina Updated", reloaded.getName());
        assertEquals("+10000000333", reloaded.getPhone());
        assertEquals("45 Restart Ave", reloaded.getAddress());
    }

    @Test
    void profileValidationRejectsBlankRequiredFieldsAndRendersBothLanguages() throws Exception {
        Path dataFile = tempDir.resolve("profile-test.dat");
        AppContext ctx = AppContext.initialize(dataFile);
        AuthController auth = new AuthController(ctx);
        DashboardController dash = new DashboardController(ctx);

        auth.login(SampleData.PATIENT_EMAIL, SampleData.PATIENT_PASSWORD);
        assertThrows(ValidationException.class,
                () -> dash.updateCurrentUserProfile("  ", "+10000000004", "1 Demo St", null, null));
        assertThrows(ValidationException.class,
                () -> dash.updateCurrentUserProfile("Alex", "", "1 Demo St", null, null));
        assertThrows(ValidationException.class,
                () -> dash.updateCurrentUserProfile("Alex", "+10000000004", "   ", null, null));
        ctx.getUserService().logout();

        auth.login(SampleData.DOCTOR_EMAIL, SampleData.DOCTOR_PASSWORD);
        assertThrows(ValidationException.class,
                () -> dash.updateCurrentUserProfile("Dr. Sara", "+10000000002", null, " ", "30.00"));
        assertThrows(ValidationException.class,
                () -> dash.updateCurrentUserProfile("Dr. Sara", "+10000000002", null, "General", ""));
        ctx.getUserService().logout();

        auth.login(SampleData.PATIENT_EMAIL, SampleData.PATIENT_PASSWORD);
        FxTestHelper.runOnFxThread(() -> {
            MainShellView shell = new MainShellView(ctx, new NavigationManager(ctx));
            ProfileView profile = new ProfileView(ctx, dash, shell);
            Label summary = (Label) ((javafx.scene.layout.VBox) profile.getChildren().get(0)).getChildren().get(1);
            assertTrue(summary.getText().contains("Email Address:"));
            assertTrue(summary.getText().contains("Address:"));

            ctx.toggleLanguage();
            profile.applyThemeAndText();
            assertTrue(summary.getText().contains("البريد الإلكتروني:"));
            assertTrue(summary.getText().contains("العنوان:"));
        });
    }

    @Test
    void patientAppointmentsBookRescheduleCancelPersistAndEnforceSecurity() {
        Path dataFile = tempDir.resolve("appt-test.dat");
        AppContext ctx = AppContext.initialize(dataFile);
        AuthController auth = new AuthController(ctx);
        NavigationManager nav = new NavigationManager(ctx);
        PatientAppointmentsController appts = new PatientAppointmentsController(ctx);

        // Doctor/Admin cannot access Patient Appointments screen or controller
        auth.login(SampleData.DOCTOR_EMAIL, SampleData.DOCTOR_PASSWORD);
        assertThrows(UnauthorizedException.class, () -> nav.navigateTo(ScreenId.PATIENT_APPOINTMENTS));
        assertThrows(UnauthorizedException.class, () -> appts.searchDoctors(""));
        ctx.getUserService().logout();

        auth.login(SampleData.PATIENT_EMAIL, SampleData.PATIENT_PASSWORD);
        nav.navigateTo(ScreenId.PATIENT_APPOINTMENTS);
        List<Doctor> doctors = appts.searchDoctors("Dermatology");
        assertEquals(1, doctors.size());
        Doctor omar = doctors.get(0);

        LocalDate workDay = nextWorkingDay(LocalDate.now().plusDays(14));
        List<LocalTime> slots = appts.getAvailableSlots(omar.getId(), workDay);
        assertFalse(slots.isEmpty());
        LocalTime firstSlot = slots.get(0);
        LocalTime secondSlot = slots.get(1);

        Appointment booked = appts.bookAppointment(omar.getId(), workDay, firstSlot, "Skin check");
        assertEquals(AppointmentStatus.PENDING, booked.getStatus());
        assertFalse(appts.getAvailableSlots(omar.getId(), workDay).contains(firstSlot));
        assertThrows(AppointmentConflictException.class,
                () -> appts.bookAppointment(omar.getId(), workDay, firstSlot, "Duplicate"));

        appts.rescheduleAppointment(booked.getAppointmentId(), workDay, secondSlot);
        assertTrue(appts.getAvailableSlots(omar.getId(), workDay).contains(firstSlot));
        assertFalse(appts.getAvailableSlots(omar.getId(), workDay).contains(secondSlot));

        // Another patient cannot cancel or reschedule patient1's appointment
        ctx.getUserService().logout();
        auth.login(SampleData.PATIENT2_EMAIL, SampleData.PATIENT_PASSWORD);
        assertThrows(UnauthorizedException.class,
                () -> appts.rescheduleAppointment(booked.getAppointmentId(), workDay, firstSlot));
        assertThrows(UnauthorizedException.class,
                () -> appts.cancelAppointment(booked.getAppointmentId()));
        ctx.getUserService().logout();

        // Restart AppContext and verify persisted appointment, then cancel it
        AppContext restarted = AppContext.initialize(dataFile);
        new AuthController(restarted).login(SampleData.PATIENT_EMAIL, SampleData.PATIENT_PASSWORD);
        PatientAppointmentsController appts2 = new PatientAppointmentsController(restarted);
        Appointment reloaded = appts2.getMyAppointments().stream()
                .filter(a -> a.getAppointmentId() == booked.getAppointmentId())
                .findFirst().orElseThrow();
        assertEquals(secondSlot, reloaded.getTime());
        appts2.cancelAppointment(reloaded.getAppointmentId());
        assertEquals(AppointmentStatus.CANCELLED, reloaded.getStatus());
    }

    @Test
    void patientMedicineExplorerAndSafetyCheckerShowStoredRulesWithoutClinicalDiagnosis() {
        Path dataFile = tempDir.resolve("med-test.dat");
        AppContext ctx = AppContext.initialize(dataFile);
        AuthController auth = new AuthController(ctx);
        NavigationManager nav = new NavigationManager(ctx);
        PatientMedicinesController meds = new PatientMedicinesController(ctx);

        auth.login(SampleData.DOCTOR_EMAIL, SampleData.DOCTOR_PASSWORD);
        assertThrows(UnauthorizedException.class, () -> nav.navigateTo(ScreenId.PATIENT_MEDICINES));
        assertThrows(UnauthorizedException.class, () -> meds.getAllMedicines());
        ctx.getUserService().logout();

        auth.login(SampleData.PATIENT_EMAIL, SampleData.PATIENT_PASSWORD);
        nav.navigateTo(ScreenId.PATIENT_MEDICINES);

        List<Medicine> byName = meds.searchMedicines(SearchMode.BY_NAME, "ParaCare");
        assertEquals(1, byName.size());
        Medicine paraCare = byName.get(0);

        List<Medicine> byIngredient = meds.searchMedicines(SearchMode.BY_INGREDIENT, "Paracetamol");
        assertEquals(2, byIngredient.size());

        List<Medicine> byDisease = meds.searchMedicines(SearchMode.BY_DISEASE, "Fever");
        assertEquals(3, byDisease.size());

        List<Medicine> alternatives = meds.findAlternatives(paraCare.getMedicineId());
        assertEquals(1, alternatives.size());
        assertEquals("FeverEase Plus", alternatives.get(0).getName());

        Medicine feverPlus = alternatives.get(0);
        Medicine ibu = meds.searchMedicines(SearchMode.BY_NAME, "IbuRelief").get(0);
        Medicine warfarin = meds.searchMedicines(SearchMode.BY_NAME, "ClotGuard").get(0);
        Medicine amoxi = meds.searchMedicines(SearchMode.BY_NAME, "AmoxiCare").get(0);

        SafetyReport report = meds.analyzeSafetyForPatient(List.of(
                paraCare.getMedicineId(), feverPlus.getMedicineId(),
                ibu.getMedicineId(), warfarin.getMedicineId(), amoxi.getMedicineId()));

        assertTrue(report.hasAlerts());
        assertTrue(report.hasHighSeverityAlerts());
        assertEquals(1, report.getAlertsByCategory(AlertCategory.DUPLICATE_INGREDIENT).size());
        assertEquals(1, report.getAlertsByCategory(AlertCategory.DRUG_INTERACTION).size());
        assertEquals(1, report.getAlertsByCategory(AlertCategory.ALLERGY_MATCH).size());
        for (SafetyAlert alert : report.getAlerts()) {
            assertFalse(alert.getRuleSource().isBlank());
            assertTrue(alert.getRuleSource().startsWith("Stored Rule:"));
        }
        assertTrue(report.getDisclaimer().contains("NOT medically validated"));
    }

    @Test
    void patientPhase4AViewsConstructAndSwitchThemeAndRtlCleanly() throws Exception {
        Path dataFile = tempDir.resolve("fx-phase4a.dat");
        AppContext ctx = AppContext.initialize(dataFile);
        new AuthController(ctx).login(SampleData.PATIENT_EMAIL, SampleData.PATIENT_PASSWORD);
        NavigationManager nav = new NavigationManager(ctx);

        FxTestHelper.runOnFxThread(() -> {
            MainShellView shell = new MainShellView(ctx, nav);
            PatientAppointmentsView apptsView = new PatientAppointmentsView(
                    ctx, new PatientAppointmentsController(ctx), shell);
            PatientMedicinesView medsView = new PatientMedicinesView(
                    ctx, new PatientMedicinesController(ctx), shell);

            ctx.toggleTheme();
            ctx.toggleLanguage();
            shell.applyThemeAndText();
            apptsView.applyThemeAndText();
            medsView.applyThemeAndText();

            assertNotNull(apptsView);
            assertNotNull(medsView);
        });
    }
}
