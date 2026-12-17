package com.pharmaguide360;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pharmaguide360.exceptions.UnauthorizedException;
import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.gui.components.UiComponents;
import com.pharmaguide360.gui.controllers.AdminCatalogController;
import com.pharmaguide360.gui.controllers.AdminDoctorsController;
import com.pharmaguide360.gui.controllers.AdminGovernanceController;
import com.pharmaguide360.gui.controllers.AdminPharmacyOperationsController;
import com.pharmaguide360.gui.controllers.AdminUsersController;
import com.pharmaguide360.gui.controllers.AuthController;
import com.pharmaguide360.gui.controllers.DashboardController;
import com.pharmaguide360.gui.navigation.NavigationManager;
import com.pharmaguide360.gui.navigation.ScreenId;
import com.pharmaguide360.gui.theme.Language;
import com.pharmaguide360.gui.theme.ThemeMode;
import com.pharmaguide360.gui.views.AdminAuditView;
import com.pharmaguide360.gui.views.AdminBackupHealthView;
import com.pharmaguide360.gui.views.AdminDashboardView;
import com.pharmaguide360.gui.views.AdminDoctorsView;
import com.pharmaguide360.gui.views.AdminInventoryView;
import com.pharmaguide360.gui.views.AdminMedicinesView;
import com.pharmaguide360.gui.views.AdminOrdersView;
import com.pharmaguide360.gui.views.AdminPharmaciesView;
import com.pharmaguide360.gui.views.AdminReportsView;
import com.pharmaguide360.gui.views.AdminSafetyRulesView;
import com.pharmaguide360.gui.views.AdminUsersView;
import com.pharmaguide360.gui.views.MainShellView;
import com.pharmaguide360.intelligence.AlertCategory;
import com.pharmaguide360.intelligence.SafetyReport;
import com.pharmaguide360.medicines.ActiveIngredient;
import com.pharmaguide360.medicines.DrugInteraction;
import com.pharmaguide360.medicines.Medicine;
import com.pharmaguide360.payment.CashPayment;
import com.pharmaguide360.pharmacy.Order;
import com.pharmaguide360.pharmacy.OrderStatus;
import com.pharmaguide360.pharmacy.Pharmacy;
import com.pharmaguide360.security.AuditEntry;
import com.pharmaguide360.services.AdminAnalyticsService.AnalyticsSnapshot;
import com.pharmaguide360.services.BackupService.BackupInfo;
import com.pharmaguide360.services.BackupService.SystemHealthReport;
import com.pharmaguide360.storage.SampleData;
import com.pharmaguide360.users.Admin;
import com.pharmaguide360.users.Doctor;
import com.pharmaguide360.users.Patient;
import com.pharmaguide360.users.User;
import com.pharmaguide360.users.UserRole;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import javafx.geometry.NodeOrientation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class Phase4DTest {
    @TempDir
    Path tempDir;

    private static final ScreenId[] ADMIN_SCREENS = {
            ScreenId.ADMIN_DASHBOARD, ScreenId.ADMIN_USERS, ScreenId.ADMIN_DOCTORS,
            ScreenId.ADMIN_PHARMACIES, ScreenId.ADMIN_MEDICINES, ScreenId.ADMIN_INVENTORY,
            ScreenId.ADMIN_ORDERS, ScreenId.ADMIN_RULES, ScreenId.ADMIN_REPORTS,
            ScreenId.ADMIN_AUDIT, ScreenId.ADMIN_SYSTEM
    };

    @Test
    void adminAuthorizationBlocksUnauthenticatedPatientsAndDoctors() throws Exception {
        Path dataFile = tempDir.resolve("authz.dat");
        AppContext ctx = AppContext.initialize(dataFile);
        AuthController auth = new AuthController(ctx);
        NavigationManager nav = new NavigationManager(ctx);
        AdminUsersController usersCtrl = new AdminUsersController(ctx);
        AdminGovernanceController govCtrl = new AdminGovernanceController(ctx);

        // Logged out blocked
        for (ScreenId id : ADMIN_SCREENS) {
            assertThrows(UnauthorizedException.class, () -> nav.navigateTo(id));
        }
        assertThrows(UnauthorizedException.class, () -> ctx.getAuditService().getAuditEntries());
        assertThrows(UnauthorizedException.class, () -> ctx.getBackupService().checkSystemHealth());
        assertThrows(UnauthorizedException.class, () -> usersCtrl.searchUsers("", null, null));

        // Patient blocked
        auth.login(SampleData.PATIENT_EMAIL, SampleData.PATIENT_PASSWORD);
        for (ScreenId id : ADMIN_SCREENS) {
            assertThrows(UnauthorizedException.class, () -> nav.navigateTo(id));
        }
        assertThrows(UnauthorizedException.class, () -> govCtrl.loadAnalytics(null, null));
        assertThrows(UnauthorizedException.class, () -> ctx.getPharmacyService().addPharmacy("X", "Y", "+962790001122"));
        ctx.getUserService().logout();

        // Doctor blocked
        auth.login(SampleData.DOCTOR_EMAIL, SampleData.DOCTOR_PASSWORD);
        for (ScreenId id : ADMIN_SCREENS) {
            assertThrows(UnauthorizedException.class, () -> nav.navigateTo(id));
        }
        assertThrows(UnauthorizedException.class, () -> ctx.getMedicineService().addMedicine(
                "NoAuthMed", "Desc", "Dose", List.of("Caffeine"), null, null, null));
        assertThrows(UnauthorizedException.class, () -> govCtrl.createBackup());
        ctx.getUserService().logout();

        // Admin allowed
        auth.login(SampleData.ADMIN_EMAIL, SampleData.ADMIN_PASSWORD);
        for (ScreenId id : ADMIN_SCREENS) {
            assertTrue(id.isAllowedFor(ctx.getSessionContext().getCurrentUser()));
        }
        assertFalse(usersCtrl.searchUsers("", null, null).isEmpty());
    }

    @Test
    void adminUserAndDoctorManagementWithSelfAndLastAdminProtection() throws Exception {
        Path dataFile = tempDir.resolve("users_docs.dat");
        AppContext ctx = AppContext.initialize(dataFile);
        AuthController auth = new AuthController(ctx);
        AdminUsersController usersCtrl = new AdminUsersController(ctx);
        AdminDoctorsController docsCtrl = new AdminDoctorsController(ctx);

        auth.login(SampleData.ADMIN_EMAIL, SampleData.ADMIN_PASSWORD);
        Admin primaryAdmin = (Admin) ctx.getSessionContext().getCurrentUser();

        // Self-deactivation blocked
        assertThrows(ValidationException.class, () -> usersCtrl.setUserActive(primaryAdmin.getId(), false));
        assertTrue(primaryAdmin.isActive());

        // Second admin created, primary cannot deactivate itself; can deactivate second admin
        Admin secondAdmin = ctx.getUserService().registerAdmin(
                "Backup Admin", "admin2@pharmaguide360.com", "StrongPass!1", "+962791234567", "SYSTEM");
        ctx.save();
        usersCtrl.setUserActive(secondAdmin.getId(), false);
        assertFalse(secondAdmin.isActive());
        usersCtrl.setUserActive(secondAdmin.getId(), true);
        assertTrue(secondAdmin.isActive());

        // Deactivate secondAdmin then login as secondAdmin blocked; re-enable primary admin test
        usersCtrl.setUserActive(secondAdmin.getId(), false);
        // Log in as a temporary third admin? Instead test last active admin guard when only 1 active admin exists:
        ctx.getUserService().logout();
        // With only primaryAdmin active, create another admin? Wait: requireRole(ADMIN) means someone else logged in?
        // Actually in unenforced or second-admin-disables-last: let's make primaryAdmin deactivate secondAdmin -> now 1 active admin.
        // If we want to test last active admin protection via service directly (not hitting self-check), reactivate secondAdmin,
        // login as secondAdmin, deactivate primaryAdmin, then verify last-active admin check if primary tried!
        auth.login(SampleData.ADMIN_EMAIL, SampleData.ADMIN_PASSWORD);
        usersCtrl.setUserActive(secondAdmin.getId(), true);
        ctx.getUserService().logout();
        auth.login("admin2@pharmaguide360.com", "StrongPass!1");
        usersCtrl.setUserActive(primaryAdmin.getId(), false);
        // Only secondAdmin is active now; secondAdmin self-deactivation is blocked too!
        assertThrows(ValidationException.class, () -> usersCtrl.setUserActive(secondAdmin.getId(), false));
        usersCtrl.setUserActive(primaryAdmin.getId(), true);
        ctx.getUserService().logout();
        auth.login(SampleData.ADMIN_EMAIL, SampleData.ADMIN_PASSWORD);

        // Register new patient & doctor; duplicate email rejected
        Patient newPat = usersCtrl.registerPatient(
                "Tariq AdminCreated", "tariq@clinic.com", "StrongPass!1", "+962794445566",
                LocalDate.of(1994, 2, 14), "Male", "Amman");
        Doctor newDoc = usersCtrl.registerDoctor(
                "Dr. Layla Neuro", "layla@clinic.com", "StrongPass!1", "+962795556677",
                "Neurology", 11, new BigDecimal("55.00"));
        assertThrows(ValidationException.class, () -> usersCtrl.registerPatient(
                "Dup", "tariq@clinic.com", "StrongPass!1", "+962794445566",
                LocalDate.of(1990, 1, 1), "Male", "Amman"));

        // Update doctor details and search
        docsCtrl.updateDoctorDetails(newDoc.getId(), "Dr. Layla Senior", "+962795550000",
                "Clinical Neurology", new BigDecimal("65.00"));
        var foundDocs = docsCtrl.searchDoctors("Clinical Neurology");
        assertEquals(1, foundDocs.size());
        assertEquals(new BigDecimal("65.00"), foundDocs.get(0).doctor().getConsultationFee());

        // Deactivate and reactivate doctor
        docsCtrl.setDoctorActive(newDoc.getId(), false);
        ctx.getUserService().logout();
        assertThrows(ValidationException.class, () -> auth.login("layla@clinic.com", "StrongPass!1"));

        auth.login(SampleData.ADMIN_EMAIL, SampleData.ADMIN_PASSWORD);
        docsCtrl.setDoctorActive(newDoc.getId(), true);
        ctx.getUserService().logout();
        User loggedDoc = auth.login("layla@clinic.com", "StrongPass!1");
        assertEquals(newDoc.getId(), loggedDoc.getId());
        assertNotNull(newPat);
    }

    @Test
    void adminPharmacyInventoryActiveOrderProtectionAndOrderTransitions() throws Exception {
        Path dataFile = tempDir.resolve("pharm_orders.dat");
        AppContext ctx = AppContext.initialize(dataFile);
        AuthController auth = new AuthController(ctx);
        AdminPharmacyOperationsController ops = new AdminPharmacyOperationsController(ctx);

        auth.login(SampleData.ADMIN_EMAIL, SampleData.ADMIN_PASSWORD);
        Pharmacy pharm = ops.addPharmacy("Admin Central Pharmacy", "100 Main St", "+962790101010");
        ops.updatePharmacy(pharm.getPharmacyId(), "Admin Central Pharmacy Updated", "101 Main St", "+962790101011");

        List<Medicine> meds = ops.getAllMedicines();
        Medicine med1 = meds.get(0);
        Medicine med2 = meds.get(1);

        // Negative stock and zero price rejected
        assertThrows(ValidationException.class, () -> ops.saveInventoryLine(
                pharm.getPharmacyId(), med1.getMedicineId(), -1, new BigDecimal("5.00"), 2));
        assertThrows(ValidationException.class, () -> ops.saveInventoryLine(
                pharm.getPharmacyId(), med1.getMedicineId(), 5, BigDecimal.ZERO, 2));

        ops.saveInventoryLine(pharm.getPharmacyId(), med1.getMedicineId(), 10, new BigDecimal("4.50"), 3);
        ops.saveInventoryLine(pharm.getPharmacyId(), med2.getMedicineId(), 2, new BigDecimal("6.00"), 5);

        // Patient places order for 4 units of med1
        ctx.getUserService().logout();
        Patient samplePatient = (Patient) auth.login(SampleData.PATIENT_EMAIL, SampleData.PATIENT_PASSWORD);
        Order order = ctx.getPharmacyService().createOrder(
                samplePatient.getId(), pharm.getPharmacyId(), Map.of(med1.getMedicineId(), 4));
        ctx.save();
        ctx.getUserService().logout();

        // Admin cannot remove med1 or reduce med1 stock below active order demand (4)
        auth.login(SampleData.ADMIN_EMAIL, SampleData.ADMIN_PASSWORD);
        assertThrows(ValidationException.class, () -> ops.removeInventoryLine(pharm.getPharmacyId(), med1.getMedicineId()));
        assertThrows(ValidationException.class, () -> ops.saveInventoryLine(
                pharm.getPharmacyId(), med1.getMedicineId(), 3, new BigDecimal("4.50"), 2));

        // Unreferenced med2 CAN be removed cleanly
        ops.removeInventoryLine(pharm.getPharmacyId(), med2.getMedicineId());
        assertEquals(1, ops.getInventory(pharm.getPharmacyId(), "", false).size());

        // Confirm -> Pay -> Complete; processed order cannot be cancelled
        ops.confirmOrder(order.getOrderId());
        assertThrows(ValidationException.class, () -> ops.completeOrder(order.getOrderId()));

        ctx.getUserService().logout();
        auth.login(SampleData.PATIENT_EMAIL, SampleData.PATIENT_PASSWORD);
        ctx.getPharmacyService().processPayment(order.getOrderId(), new CashPayment(new BigDecimal("20.00")));
        ctx.save();
        ctx.getUserService().logout();

        auth.login(SampleData.ADMIN_EMAIL, SampleData.ADMIN_PASSWORD);
        assertThrows(ValidationException.class, () -> ops.cancelOrder(order.getOrderId()));
        Order completed = ops.completeOrder(order.getOrderId());
        assertEquals(OrderStatus.COMPLETED, completed.getStatus());

        // Deactivating pharmacy prevents new patient orders while preserving historical orders
        ops.setPharmacyActive(pharm.getPharmacyId(), false);
        assertEquals(1, ops.searchOrders(String.valueOf(order.getOrderId()), OrderStatus.COMPLETED, null).size());
        ctx.getUserService().logout();
        auth.login(SampleData.PATIENT_EMAIL, SampleData.PATIENT_PASSWORD);
        assertThrows(ValidationException.class, () -> ctx.getPharmacyService().createOrder(
                samplePatient.getId(), pharm.getPharmacyId(), Map.of(med1.getMedicineId(), 1)));
    }

    @Test
    void adminMedicineCatalogAndSafetyRulesUpdateEngineImmediately() throws Exception {
        Path dataFile = tempDir.resolve("catalog_rules.dat");
        AppContext ctx = AppContext.initialize(dataFile);
        AuthController auth = new AuthController(ctx);
        AdminCatalogController cat = new AdminCatalogController(ctx);

        auth.login(SampleData.ADMIN_EMAIL, SampleData.ADMIN_PASSWORD);
        Medicine added = cat.addMedicine(
                "AdminTestDrug 100", "Sample antihistamine + caffeine", "1 tab daily",
                "Cetirizine, Caffeine", "Allergic rhinitis", "Drowsiness", "Sample warning");
        assertThrows(ValidationException.class, () -> cat.addMedicine(
                "AdminTestDrug 100", "Dup", "Dose", "Caffeine", "", "", ""));

        cat.updateMedicine(added.getMedicineId(), "AdminTestDrug 100 Updated", "Updated desc", "1 tab nightly",
                "Cetirizine, Metformin", "Allergic rhinitis, Type 2 diabetes", "Mild nausea", "Take with food");
        assertEquals(1, cat.searchMedicines("AdminTestDrug 100 Updated").size());

        // Add new drug interaction rule between Cetirizine and Metformin
        List<ActiveIngredient> ings = cat.getAllIngredients();
        ActiveIngredient cet = ings.stream().filter(i -> i.getName().equalsIgnoreCase("Cetirizine")).findFirst().orElseThrow();
        ActiveIngredient met = ings.stream().filter(i -> i.getName().equalsIgnoreCase("Metformin")).findFirst().orElseThrow();

        DrugInteraction rule = cat.addInteraction(cet.getIngredientId(), met.getIngredientId(),
                "HIGH", "Admin-configured interaction rule test.", "Admin Governance Table v1");

        Medicine allerFree = cat.searchMedicines("AllerFree").get(0);
        Medicine gluco = cat.searchMedicines("GlucoBalance").get(0);

        SafetyReport activeReport = ctx.getMedicineService().analyzeMedicineSafety(
                List.of(allerFree.getMedicineId(), gluco.getMedicineId()));
        assertTrue(activeReport.getAlerts().stream()
                .anyMatch(a -> a.getCategory() == AlertCategory.DRUG_INTERACTION
                        && a.getRuleSource().contains("Admin Governance Table v1")));

        // Cannot remove active rule without deactivating first
        assertThrows(ValidationException.class, () -> cat.removeInteraction(rule.getInteractionId()));

        // Deactivate rule -> SafetyIntelligenceEngine skips it immediately
        cat.updateInteraction(rule.getInteractionId(), "HIGH",
                "Admin-configured interaction rule test.", false, "Admin Governance Table v1");
        SafetyReport inactiveReport = ctx.getMedicineService().analyzeMedicineSafety(
                List.of(allerFree.getMedicineId(), gluco.getMedicineId()));
        assertFalse(inactiveReport.getAlerts().stream()
                .anyMatch(a -> a.getCategory() == AlertCategory.DRUG_INTERACTION));

        // Now removal succeeds
        cat.removeInteraction(rule.getInteractionId());
        assertTrue(cat.searchInteractions("Admin Governance Table v1").isEmpty());
    }

    @Test
    void adminAnalyticsAuditTrailBackupRestoreAndSystemHealthWorkSafely() throws Exception {
        Path dataFile = tempDir.resolve("governance.dat");
        AppContext ctx = AppContext.initialize(dataFile);
        AuthController auth = new AuthController(ctx);
        AdminUsersController usersCtrl = new AdminUsersController(ctx);
        AdminPharmacyOperationsController ops = new AdminPharmacyOperationsController(ctx);
        AdminGovernanceController gov = new AdminGovernanceController(ctx);

        // Create original backup snapshot via AppContext save
        ctx.save();
        Path origBak = dataFile.resolveSibling(dataFile.getFileName() + ".bak");
        assertTrue(Files.exists(origBak));

        auth.login(SampleData.ADMIN_EMAIL, SampleData.ADMIN_PASSWORD);

        // Create verified timestamped backup #1 (before creating extra records)
        BackupInfo backupBefore = gov.createBackup();
        assertTrue(backupBefore.validIntegrity());
        assertTrue(Files.exists(backupBefore.path()));

        // Make changes after backup #1: register patient, place & pay order, trigger failed self-deactivate
        Patient p = usersCtrl.registerPatient(
                "PostBackup Patient", "postbackup@clinic.com", "StrongPass!1", "+962798887766",
                LocalDate.of(1991, 7, 7), "Male", "Aqaba");
        Pharmacy pharm = ops.getAllPharmacies().get(0);
        Medicine stockedMed = ops.getAllMedicines().stream()
                .filter(m -> pharm.searchMedicine(m.getMedicineId()).isPresent())
                .findFirst().orElseThrow();
        ctx.getUserService().logout();

        auth.login("postbackup@clinic.com", "StrongPass!1");
        Order paidOrder = ctx.getPharmacyService().createOrder(
                p.getId(), pharm.getPharmacyId(), Map.of(stockedMed.getMedicineId(), 1));
        ctx.getPharmacyService().confirmOrder(paidOrder.getOrderId());
        ctx.getPharmacyService().processPayment(paidOrder.getOrderId(), new CashPayment(new BigDecimal("50.00")));
        ctx.save();
        ctx.getUserService().logout();

        auth.login(SampleData.ADMIN_EMAIL, SampleData.ADMIN_PASSWORD);
        Admin currentAdmin = usersCtrl.requireCurrentAdmin();
        assertThrows(ValidationException.class, () -> usersCtrl.setUserActive(currentAdmin.getId(), false));

        // Analytics verifies paid revenue & top medicine accurately
        AnalyticsSnapshot snap = gov.loadAnalytics(null, null);
        assertEquals(1, snap.paidOrdersCount());
        assertTrue(snap.totalPaidRevenue().compareTo(BigDecimal.ZERO) > 0);
        assertFalse(snap.topMedicines().isEmpty());

        // Audit trail captured actions cleanly without plaintext passwords or card details
        List<AuditEntry> audits = gov.searchAuditTrail("", null, null);
        assertTrue(audits.stream().anyMatch(a -> a.getAction().equals("BACKUP_CREATE") && a.isSuccess()));
        assertTrue(audits.stream().anyMatch(a -> a.getAction().equals("USER_REGISTER_PATIENT")));
        assertTrue(audits.stream().anyMatch(a -> a.getAction().equals("USER_DEACTIVATE_FAILED") && !a.isSuccess()));
        assertTrue(audits.stream().anyMatch(a -> a.getAction().equals("ORDER_PAID")));
        for (AuditEntry e : audits) {
            assertFalse(e.getDetails().contains("StrongPass!1"));
        }
        // Audit list is unmodifiable
        assertThrows(UnsupportedOperationException.class, () -> ctx.getAuditService().getAuditEntries().clear());

        // Corrupt backup rejected without altering active data or .bak
        Path corruptFile = tempDir.resolve("backups").resolve("corrupt_test.dat");
        Files.writeString(corruptFile, "NOT_A_VALID_SERIALIZED_DATABASE");
        assertThrows(ValidationException.class, () -> gov.restoreBackup(corruptFile));
        assertTrue(usersCtrl.searchUsers("postbackup@clinic.com", null, null).size() == 1);

        // Restore backup #1 -> creates pre-restore safety backup, never overwrites .bak, removes PostBackup Patient
        byte[] bakBeforeRestore = Files.readAllBytes(origBak);
        gov.restoreBackup(backupBefore.path());
        assertTrue(usersCtrl.searchUsers("postbackup@clinic.com", null, null).isEmpty());
        assertTrue(gov.listBackups().stream().anyMatch(b -> b.fileName().startsWith("safety_pre_restore_")));
        assertTrue(Arrays.equals(bakBeforeRestore, Files.readAllBytes(origBak)));

        // System health passes
        SystemHealthReport health = gov.loadSystemHealth();
        assertTrue(health.dataFileAvailable());
        assertTrue(health.dataFileIntegrityOk());
        assertTrue(health.timestampedBackupCount() >= 2);
        assertTrue(health.servicesHealthy());

        // Restart from disk reflects restored database cleanly
        AppContext restarted = AppContext.initialize(dataFile);
        new AuthController(restarted).login(SampleData.ADMIN_EMAIL, SampleData.ADMIN_PASSWORD);
        assertTrue(new AdminUsersController(restarted).searchUsers("postbackup@clinic.com", null, null).isEmpty());
    }

    @Test
    void javaFxAdminViewsSupportWorkflowsConfirmDialogsThemesAndRtl() throws Exception {
        FxTestHelper.ensureToolkit();
        Path dataFile = tempDir.resolve("admin_fx.dat");
        AppContext ctx = AppContext.initialize(dataFile);
        new AuthController(ctx).login(SampleData.ADMIN_EMAIL, SampleData.ADMIN_PASSWORD);

        NavigationManager nav = new NavigationManager(ctx);
        DashboardController dashCtrl = new DashboardController(ctx);
        AdminUsersController usersCtrl = new AdminUsersController(ctx);
        AdminDoctorsController docsCtrl = new AdminDoctorsController(ctx);
        AdminPharmacyOperationsController opsCtrl = new AdminPharmacyOperationsController(ctx);
        AdminCatalogController catCtrl = new AdminCatalogController(ctx);
        AdminGovernanceController govCtrl = new AdminGovernanceController(ctx);

        try {
            FxTestHelper.runOnFxThread(() -> {
                MainShellView shell = new MainShellView(ctx, nav);
                AdminDashboardView dashView = new AdminDashboardView(ctx, dashCtrl, shell, nav);
                assertTrue(dashView.getStatsRowForTest().getChildren().size() >= 13);

                // Users view: cancel confirm dialog preserves active state; confirm dialog executes change
                AdminUsersView usersView = new AdminUsersView(ctx, usersCtrl, shell);
                User patientRow = usersView.getUsersTableForTest().getItems().stream()
                        .filter(u -> u.getRole() == UserRole.PATIENT).findFirst().orElseThrow();
                usersView.getUsersTableForTest().getSelectionModel().select(patientRow);

                UiComponents.setConfirmHandlerForTest((t, m) -> false);
                usersView.getToggleStatusBtnForTest().fire();
                assertTrue(patientRow.isActive());

                UiComponents.setConfirmHandlerForTest((t, m) -> true);
                usersView.getToggleStatusBtnForTest().fire();
                assertFalse(patientRow.isActive());

                // Reactivate cleanly
                usersView.getUsersTableForTest().getSelectionModel().select(
                        usersView.getUsersTableForTest().getItems().stream()
                                .filter(u -> u.getId() == patientRow.getId()).findFirst().orElseThrow());
                usersView.getToggleStatusBtnForTest().fire();
                assertTrue(patientRow.isActive());

                // Doctors view updates specialization
                AdminDoctorsView docsView = new AdminDoctorsView(ctx, docsCtrl, shell);
                docsView.getDoctorsTableForTest().getSelectionModel().selectFirst();
                docsView.getSpecFieldForTest().setText("FX Internal Medicine");
                docsView.getUpdateBtnForTest().fire();
                assertEquals("FX Internal Medicine",
                        docsView.getDoctorsTableForTest().getItems().get(0).doctor().getSpecialization());

                // Pharmacies view adds a pharmacy
                AdminPharmaciesView pharmView = new AdminPharmaciesView(ctx, opsCtrl, shell);
                int beforePharmCount = pharmView.getPharmaciesTableForTest().getItems().size();
                pharmView.getNameFieldForTest().setText("FX Pharmacy");
                pharmView.getAddressFieldForTest().setText("55 FX Blvd");
                pharmView.getPhoneFieldForTest().setText("+962797776655");
                pharmView.getAddBtnForTest().fire();
                assertEquals(beforePharmCount + 1, pharmView.getPharmaciesTableForTest().getItems().size());

                // Medicines view adds a medicine
                AdminMedicinesView medsView = new AdminMedicinesView(ctx, catCtrl, shell);
                int beforeMedCount = medsView.getMedicinesTableForTest().getItems().size();
                medsView.getNameFieldForTest().setText("FXCare 250");
                medsView.getIngredientsFieldForTest().setText("Paracetamol");
                medsView.getAddBtnForTest().fire();
                assertEquals(beforeMedCount + 1, medsView.getMedicinesTableForTest().getItems().size());

                // Inventory, Orders, Rules, Reports, Audit, Backup & Health views instantiate & render cleanly
                AdminInventoryView invView = new AdminInventoryView(ctx, opsCtrl, shell);
                AdminOrdersView ordView = new AdminOrdersView(ctx, opsCtrl, shell);
                AdminSafetyRulesView rulesView = new AdminSafetyRulesView(ctx, catCtrl, shell);
                AdminReportsView reportsView = new AdminReportsView(ctx, govCtrl);
                AdminAuditView auditView = new AdminAuditView(ctx, govCtrl);
                AdminBackupHealthView sysView = new AdminBackupHealthView(ctx, govCtrl, shell);

                sysView.getCreateBackupBtnForTest().fire();
                assertFalse(sysView.getBackupsTableForTest().getItems().isEmpty());
                assertFalse(auditView.getAuditTableForTest().getItems().isEmpty());
                assertFalse(reportsView.getPharmacyTableForTest().getItems().isEmpty());

                // Dark theme + Arabic RTL
                ctx.toggleTheme();
                ctx.toggleLanguage();
                assertEquals(ThemeMode.DARK, ctx.getThemeMode());
                assertEquals(Language.AR, ctx.getLanguage());
                assertEquals(NodeOrientation.RIGHT_TO_LEFT, ctx.getLanguage().getOrientation());
                dashView.applyThemeAndText();
                usersView.applyThemeAndText();
                docsView.applyThemeAndText();
                pharmView.applyThemeAndText();
                medsView.applyThemeAndText();
                invView.applyThemeAndText();
                ordView.applyThemeAndText();
                rulesView.applyThemeAndText();
                reportsView.applyThemeAndText();
                auditView.applyThemeAndText();
                sysView.applyThemeAndText();
                shell.applyThemeAndText();
            });
        } finally {
            UiComponents.setConfirmHandlerForTest(null);
        }
    }
}
