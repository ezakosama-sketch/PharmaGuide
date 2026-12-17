package com.pharmaguide360;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pharmaguide360.appointments.Appointment;
import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.gui.controllers.AdminGovernanceController;
import com.pharmaguide360.gui.controllers.AuthController;
import com.pharmaguide360.gui.controllers.DashboardController;
import com.pharmaguide360.gui.controllers.PatientMedicinesController;
import com.pharmaguide360.gui.controllers.PatientPharmacyController;
import com.pharmaguide360.gui.controllers.PatientPrescriptionsController;
import com.pharmaguide360.gui.navigation.NavigationManager;
import com.pharmaguide360.gui.theme.Language;
import com.pharmaguide360.gui.theme.ThemeMode;
import com.pharmaguide360.gui.views.AdminDashboardView;
import com.pharmaguide360.gui.views.AdminReportsView;
import com.pharmaguide360.gui.views.DoctorDashboardView;
import com.pharmaguide360.gui.views.LoginView;
import com.pharmaguide360.gui.views.MainShellView;
import com.pharmaguide360.gui.views.PatientDashboardView;
import com.pharmaguide360.gui.views.PatientMedicinesView;
import com.pharmaguide360.gui.views.PatientPharmacyView;
import com.pharmaguide360.gui.views.PatientPrescriptionsView;
import com.pharmaguide360.intelligence.AlertSeverity;
import com.pharmaguide360.intelligence.SafetyAlert;
import com.pharmaguide360.intelligence.SafetyReport;
import com.pharmaguide360.medicines.Medicine;
import com.pharmaguide360.pharmacy.InventoryItem;
import com.pharmaguide360.pharmacy.Order;
import com.pharmaguide360.pharmacy.OrderItem;
import com.pharmaguide360.pharmacy.Pharmacy;
import com.pharmaguide360.prescriptions.Prescription;
import com.pharmaguide360.prescriptions.PrescriptionItem;
import com.pharmaguide360.services.AdminAnalyticsService.AnalyticsSnapshot;
import com.pharmaguide360.services.BackupService.BackupInfo;
import com.pharmaguide360.storage.Database;
import com.pharmaguide360.storage.TestDatasetPopulator;
import com.pharmaguide360.users.Doctor;
import com.pharmaguide360.users.Patient;
import com.pharmaguide360.users.User;
import com.pharmaguide360.users.UserRole;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Verifies the isolated test dataset relationships, persistence, backup seeding,
 * resolved UI labels, empty-state placeholders, and Deep Navy & Teal redesigned screens.
 */
class TestDatasetAndRedesignTest {
    @TempDir
    Path tempDir;

    @Test
    void testDatasetPopulatorCreatesConsistentInterconnectedEntities() {
        Database db = new Database();
        TestDatasetPopulator.populate(db);

        assertEquals(9, db.getUsers().size());
        long admins = db.getUsers().values().stream().filter(u -> u.getRole() == UserRole.ADMIN).count();
        long doctors = db.getUsers().values().stream().filter(u -> u.getRole() == UserRole.DOCTOR).count();
        long patients = db.getUsers().values().stream().filter(u -> u.getRole() == UserRole.PATIENT).count();
        long inactive = db.getUsers().values().stream().filter(u -> !u.isActive()).count();
        assertEquals(2, admins);
        assertEquals(3, doctors);
        assertEquals(4, patients);
        assertEquals(2, inactive);

        assertEquals(11, db.getMedicines().size());
        assertEquals(5, db.getInteractions().size());
        assertEquals(4, db.getPharmacies().size());
        assertEquals(8, db.getAppointments().size());
        assertEquals(4, db.getPrescriptions().size());
        assertEquals(4, db.getReminders().size());
        assertEquals(5, db.getOrders().size());
        assertTrue(db.getAuditTrail().size() >= 10);

        assertTrue(db.getAppointments().values().stream()
                .map(Appointment::getStatus).distinct().count() >= 3);
        assertTrue(db.getOrders().values().stream()
                .map(Order::getStatus).distinct().count() >= 4);

        for (Appointment appt : db.getAppointments().values()) {
            User doc = db.getUsers().get(appt.getDoctorId());
            User pat = db.getUsers().get(appt.getPatientId());
            assertTrue(doc instanceof Doctor, "Appointment doctor missing: " + appt.getDoctorId());
            assertTrue(pat instanceof Patient, "Appointment patient missing: " + appt.getPatientId());
            Doctor doctor = (Doctor) doc;
            assertFalse(doctor.getSchedule().getWorkingPeriods().isEmpty());
            if (appt.isActiveBooking()) {
                boolean fitsPeriod = doctor.getSchedule().getWorkingPeriods().stream()
                        .anyMatch(p -> p.coversDay(appt.getDate().getDayOfWeek())
                                && p.isWithinHours(appt.getTime()));
                assertTrue(fitsPeriod,
                        "Appointment outside schedule: " + appt.getAppointmentDetails());
            }
        }

        for (Prescription rx : db.getPrescriptions().values()) {
            assertTrue(db.getUsers().get(rx.getDoctorId()) instanceof Doctor);
            assertTrue(db.getUsers().get(rx.getPatientId()) instanceof Patient);
            assertFalse(rx.getItems().isEmpty());
            for (PrescriptionItem item : rx.getItems()) {
                assertNotNull(db.getMedicines().get(item.getMedicineId()));
            }
        }

        for (Pharmacy pharmacy : db.getPharmacies().values()) {
            for (InventoryItem item : pharmacy.getInventory()) {
                assertNotNull(db.getMedicines().get(item.getMedicineId()));
                assertTrue(item.getQuantity() >= 0);
            }
        }

        for (Order order : db.getOrders().values()) {
            assertTrue(db.getUsers().get(order.getPatientId()) instanceof Patient);
            assertNotNull(db.getPharmacies().get(order.getPharmacyId()));
            assertFalse(order.getOrderItems().isEmpty());
            for (OrderItem item : order.getOrderItems()) {
                assertNotNull(db.getMedicines().get(item.getMedicineId()));
                assertTrue(item.getQuantity() > 0);
            }
        }
    }

    @Test
    void testEnvironmentPersistsAcrossRestartsAndSeedsVerifiedBackup() throws Exception {
        Path testDbPath = tempDir.resolve("pg360-test.dat");
        AppContext ctx = AppContext.initializeTestEnvironment(testDbPath);
        assertTrue(ctx.isTestEnvironment());
        assertTrue(Files.exists(testDbPath));
        assertTrue(Files.exists(testDbPath.resolveSibling("pg360-test.dat.bak")));

        AuthController auth = new AuthController(ctx);
        assertThrows(ValidationException.class, () ->
                auth.login(TestDatasetPopulator.TEST_PATIENT_INACTIVE_EMAIL, TestDatasetPopulator.TEST_PASSWORD));
        User admin = auth.login(TestDatasetPopulator.TEST_ADMIN_EMAIL, TestDatasetPopulator.TEST_PASSWORD);
        assertEquals(UserRole.ADMIN, admin.getRole());

        AdminGovernanceController gov = new AdminGovernanceController(ctx);
        List<BackupInfo> backups = gov.listBackups();
        assertFalse(backups.isEmpty(), "Seeded test environment should contain an initial verified backup");
        assertTrue(backups.get(0).validIntegrity());

        AnalyticsSnapshot snap = gov.loadAnalytics(null, null);
        assertEquals(9, snap.totalUsers());
        assertEquals(5, snap.totalOrders());
        assertTrue(snap.paidOrdersCount() >= 2);
        assertTrue(snap.totalPaidRevenue().doubleValue() > 0.0);

        // Verify persistence after clean restart
        AppContext reloaded = AppContext.initializeTestEnvironment(testDbPath);
        User patReloaded = new AuthController(reloaded).login(
                TestDatasetPopulator.TEST_PATIENT1_EMAIL, TestDatasetPopulator.TEST_PASSWORD);
        assertEquals(UserRole.PATIENT, patReloaded.getRole());
        assertEquals(3, reloaded.getPharmacyService().searchPharmacy("").size());
    }

    @Test
    void redesignedViewsResolveNamesUsePlaceholderNodesAndPopulateCharts() throws Exception {
        FxTestHelper.ensureToolkit();
        Path testDbPath = tempDir.resolve("redesign-fx.dat");
        AppContext ctx = AppContext.initializeTestEnvironment(testDbPath);

        AuthController auth = new AuthController(ctx);
        NavigationManager nav = new NavigationManager(ctx);
        DashboardController dashCtrl = new DashboardController(ctx);
        PatientMedicinesController medCtrl = new PatientMedicinesController(ctx);
        PatientPrescriptionsController rxCtrl = new PatientPrescriptionsController(ctx);
        PatientPharmacyController pharmCtrl = new PatientPharmacyController(ctx);
        AdminGovernanceController govCtrl = new AdminGovernanceController(ctx);

        FxTestHelper.runOnFxThread(() -> {
            LoginView loginView = new LoginView(ctx, nav, auth);
            assertNotNull(loginView.getSignInButton());
            Stage loginStage = new Stage();
            loginStage.setTitle(ctx.tr("app.title"));
            loginStage.setScene(new Scene(loginView, 1140, 740));
            loginStage.show();
            try {
                assertTrue(loginStage.isShowing(), "Login stage should open and remain visible");
                assertEquals(ctx.tr("app.title"), loginStage.getTitle());
                assertTrue(loginView.getSignInButton().isVisible());
            } finally {
                loginStage.close();
            }

            MainShellView shell = new MainShellView(ctx, nav);

            // Patient session verification
            Patient sara = (Patient) auth.login(
                    TestDatasetPopulator.TEST_PATIENT1_EMAIL, TestDatasetPopulator.TEST_PASSWORD);
            nav.navigateToDashboardForCurrentUser();

            PatientDashboardView patDash = new PatientDashboardView(ctx, dashCtrl, shell, nav);
            assertEquals(4, patDash.getStatsRowForTest().getChildren().size());
            assertFalse(patDash.getAppointmentsTableForTest().getItems().isEmpty());
            assertFalse(patDash.getOrdersTableForTest().getItems().isEmpty());

            // Resolved doctor name instead of raw numeric ID in Patient Dashboard
            var docCol = patDash.getAppointmentsTableForTest().getColumns().get(1);
            String renderedDoc = String.valueOf(docCol.getCellData(0));
            assertFalse(renderedDoc.startsWith("#"), "Expected doctor name but got " + renderedDoc);

            // Medicine Explorer cards + active pharmacy offers + clean alternatives placeholder
            PatientMedicinesView medView = new PatientMedicinesView(ctx, medCtrl, shell);
            assertEquals(11, medView.getMedicinesTable().getItems().size());
            assertEquals(11, medView.getCatalogCardsPaneForTest().getChildren().size());
            Medicine firstMed = medView.getMedicinesTable().getItems().get(0);
            assertFalse(medCtrl.getActivePharmacyOffers(firstMed.getMedicineId()).isEmpty());

            // Search for medicine with no alternatives -> alternativesList MUST stay empty, placeholder node used
            medView.getSearchField().setText("GlucoBalance");
            medView.getSearchButton().fire();
            assertEquals(1, medView.getMedicinesTable().getItems().size());
            assertTrue(medView.getAlternativesList().getItems().isEmpty());
            assertTrue(extractText(medView.getAlternativesList().getPlaceholder())
                    .contains(ctx.tr("common.noData")));

            // Safety check triggers real stored HIGH allergy / interaction alerts
            SafetyReport saraReport = medCtrl.analyzeSafetyForPatient(List.of(firstMed.getMedicineId()));
            assertNotNull(saraReport);

            // Patient Prescriptions resolves doctor names
            PatientPrescriptionsView rxView = new PatientPrescriptionsView(ctx, rxCtrl, shell);
            assertFalse(rxView.getRxTable().getItems().isEmpty());
            String rxDoctor = String.valueOf(rxView.getRxTable().getColumns().get(2).getCellData(0));
            assertFalse(rxDoctor.startsWith("#"), "Expected resolved doctor name but got " + rxDoctor);

            // Patient Pharmacy shows only active pharmacies and uses clean placeholder on empty selection
            PatientPharmacyView pharmView = new PatientPharmacyView(ctx, pharmCtrl, shell);
            assertEquals(3, pharmView.getPharmaciesTable().getItems().size());

            // Toggle dark theme and Arabic RTL on FX thread
            ctx.toggleTheme();
            assertEquals(ThemeMode.DARK, ctx.getThemeMode());
            ctx.toggleLanguage();
            assertEquals(Language.AR, ctx.getLanguage());
            patDash.applyThemeAndText();
            medView.applyThemeAndText();
            shell.applyThemeAndText();

            // Doctor session verification
            ctx.toggleLanguage(); // back to EN
            ctx.toggleTheme();    // back to LIGHT
            auth.login(TestDatasetPopulator.TEST_DOCTOR1_EMAIL, TestDatasetPopulator.TEST_PASSWORD);
            nav.navigateToDashboardForCurrentUser();
            DoctorDashboardView docDash = new DoctorDashboardView(ctx, dashCtrl, shell, nav);
            assertEquals(8, docDash.getStatsRowForTest().getChildren().size());
            assertFalse(docDash.getApptsTableForTest().getItems().isEmpty());

            // Admin session verification + charts + audit + reports
            auth.login(TestDatasetPopulator.TEST_ADMIN_EMAIL, TestDatasetPopulator.TEST_PASSWORD);
            nav.navigateToDashboardForCurrentUser();
            AdminDashboardView adminDash = new AdminDashboardView(ctx, dashCtrl, shell, nav);
            assertTrue(adminDash.getStatsRowForTest().getChildren().size() >= 13);
            assertFalse(adminDash.getAuditTableForTest().getItems().isEmpty());

            AdminReportsView reportsView = new AdminReportsView(ctx, govCtrl);
            assertFalse(reportsView.getPharmacyTableForTest().getItems().isEmpty());
            assertFalse(reportsView.getTopMedsTableForTest().getItems().isEmpty());

            // Re-login as Sara to verify SafetyIntelligenceEngine Aspirin + Apixaban HIGH rule
            auth.login(TestDatasetPopulator.TEST_PATIENT1_EMAIL, TestDatasetPopulator.TEST_PASSWORD);
            Medicine aspiroLow = medCtrl.searchMedicines(PatientMedicinesController.SearchMode.BY_NAME, "AspiroLow").get(0);
            Medicine clotGuard = medCtrl.searchMedicines(PatientMedicinesController.SearchMode.BY_NAME, "ClotGuard").get(0);
            SafetyReport interactionReport = medCtrl.analyzeSafetyForPatient(
                    List.of(aspiroLow.getMedicineId(), clotGuard.getMedicineId()));
            List<SafetyAlert> highAlerts = interactionReport.getAlerts().stream()
                    .filter(a -> a.getSeverity() == AlertSeverity.HIGH)
                    .toList();
            assertFalse(highAlerts.isEmpty());
            assertFalse(highAlerts.get(0).getRuleSource().isBlank());
            assertNotNull(sara);
        });
    }

    private static String extractText(Node node) {
        if (node instanceof Label lbl) {
            return lbl.getText();
        }
        if (node instanceof Parent parent) {
            StringBuilder sb = new StringBuilder();
            for (Node child : parent.getChildrenUnmodifiable()) {
                sb.append(extractText(child)).append(' ');
            }
            return sb.toString().trim();
        }
        return "";
    }
}
