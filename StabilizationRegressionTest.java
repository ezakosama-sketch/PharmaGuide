package com.pharmaguide360;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pharmaguide360.appointments.Appointment;
import com.pharmaguide360.appointments.AppointmentStatus;
import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.gui.controllers.AdminCatalogController;
import com.pharmaguide360.gui.controllers.AdminDoctorsController;
import com.pharmaguide360.gui.controllers.AdminGovernanceController;
import com.pharmaguide360.gui.controllers.AdminPharmacyOperationsController;
import com.pharmaguide360.gui.controllers.AdminUsersController;
import com.pharmaguide360.gui.controllers.AuthController;
import com.pharmaguide360.gui.controllers.DoctorAppointmentsController;
import com.pharmaguide360.gui.controllers.DoctorPatientsController;
import com.pharmaguide360.gui.controllers.DoctorPrescriptionsController;
import com.pharmaguide360.gui.controllers.PatientAppointmentsController;
import com.pharmaguide360.gui.controllers.PatientMedicalHistoryController;
import com.pharmaguide360.gui.controllers.PatientPharmacyController;
import com.pharmaguide360.gui.controllers.PatientPharmacyController.DemoCardScenario;
import com.pharmaguide360.gui.controllers.PatientPrescriptionsController;
import com.pharmaguide360.gui.navigation.NavigationManager;
import com.pharmaguide360.gui.theme.Language;
import com.pharmaguide360.gui.views.AdminAuditView;
import com.pharmaguide360.gui.views.AdminDoctorsView;
import com.pharmaguide360.gui.views.AdminMedicinesView;
import com.pharmaguide360.gui.views.AdminOrdersView;
import com.pharmaguide360.gui.views.AdminUsersView;
import com.pharmaguide360.gui.views.DoctorAppointmentsView;
import com.pharmaguide360.gui.views.MainShellView;
import com.pharmaguide360.gui.views.PatientMedicalHistoryView;
import com.pharmaguide360.medical.Allergy;
import com.pharmaguide360.medical.MedicalHistory;
import com.pharmaguide360.medicines.Medicine;
import com.pharmaguide360.payment.PaymentResult;
import com.pharmaguide360.pharmacy.InventoryItem;
import com.pharmaguide360.pharmacy.Order;
import com.pharmaguide360.pharmacy.OrderStatus;
import com.pharmaguide360.pharmacy.Pharmacy;
import com.pharmaguide360.prescriptions.MedicationReminder;
import com.pharmaguide360.prescriptions.Prescription;
import com.pharmaguide360.security.AuditEntry;
import com.pharmaguide360.services.AdminAnalyticsService.AnalyticsSnapshot;
import com.pharmaguide360.services.BackupService.BackupInfo;
import com.pharmaguide360.services.PrescriptionService.DraftItem;
import com.pharmaguide360.storage.SampleData;
import com.pharmaguide360.users.Doctor;
import com.pharmaguide360.users.Patient;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import javafx.event.ActionEvent;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StabilizationRegressionTest {
    @TempDir
    Path tempDir;

    private static LocalDate nextMonday() {
        return LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.MONDAY));
    }

    @Test
    void patientCartClearsOnLogoutAndUserSwitch() throws Exception {
        Path dataFile = tempDir.resolve("cart_isolation.dat");
        AppContext ctx = AppContext.initialize(dataFile);
        AuthController auth = new AuthController(ctx);
        NavigationManager nav = new NavigationManager(ctx);
        PatientPharmacyController pharmCtrl = new PatientPharmacyController(ctx);

        // 1-2: Patient A logs in and adds an item to cart
        Patient patientA = (Patient) auth.login(SampleData.PATIENT_EMAIL, SampleData.PATIENT_PASSWORD);
        Pharmacy activePharmacy = pharmCtrl.searchPharmacies("").get(0);
        InventoryItem item = pharmCtrl.searchPharmacyInventory(activePharmacy.getPharmacyId(), "").get(0);
        pharmCtrl.addToCart(activePharmacy.getPharmacyId(), item.getMedicineId(), "2");
        assertEquals(1, pharmCtrl.getCartLines().size());
        assertEquals(activePharmacy.getPharmacyId(), pharmCtrl.getCartPharmacyId());
        assertEquals(patientA.getId(), pharmCtrl.getCartOwnerPatientId());

        // 3-4: Patient A logs out -> cart & selected pharmacy cleared
        nav.logout();
        assertNull(pharmCtrl.getCartPharmacyId());
        assertNull(pharmCtrl.getCartOwnerPatientId());

        // 5-7: Patient B logs in during same session -> sees empty cart and cannot submit Patient A's cart
        auth.login(SampleData.PATIENT2_EMAIL, SampleData.PATIENT_PASSWORD);
        assertTrue(pharmCtrl.getCartLines().isEmpty());
        assertEquals(new BigDecimal("0.00"), pharmCtrl.getCartTotal());
        assertThrows(ValidationException.class, () -> pharmCtrl.placeOrderFromCart(true));

        // Defensive check: direct session user swap without logout also clears previous owner's cart
        pharmCtrl.addToCart(activePharmacy.getPharmacyId(), item.getMedicineId(), "1");
        assertEquals(1, pharmCtrl.getCartLines().size());
        ctx.getSessionContext().setCurrentUser(patientA);
        assertTrue(pharmCtrl.getCartLines().isEmpty());
        assertNull(pharmCtrl.getCartPharmacyId());
    }

    @Test
    void inactivePharmaciesHiddenFromPatientSearchAndBlockedFromOrdering() throws Exception {
        Path dataFile = tempDir.resolve("inactive_pharm.dat");
        AppContext ctx = AppContext.initialize(dataFile);
        AuthController auth = new AuthController(ctx);
        AdminPharmacyOperationsController adminOps = new AdminPharmacyOperationsController(ctx);
        PatientPharmacyController patientCtrl = new PatientPharmacyController(ctx);

        auth.login(SampleData.ADMIN_EMAIL, SampleData.ADMIN_PASSWORD);
        List<Pharmacy> all = adminOps.getAllPharmacies();
        assertTrue(all.size() >= 2);
        Pharmacy activePharm = all.get(0);
        Pharmacy inactivePharm = all.get(1);
        Medicine stockedMed = adminOps.getAllMedicines().stream()
                .filter(m -> inactivePharm.searchMedicine(m.getMedicineId()).isPresent())
                .findFirst().orElseThrow();
        Medicine activeMed = adminOps.getAllMedicines().stream()
                .filter(m -> activePharm.searchMedicine(m.getMedicineId()).isPresent())
                .findFirst().orElseThrow();
        adminOps.setPharmacyActive(inactivePharm.getPharmacyId(), false);
        assertEquals(2, adminOps.searchPharmacies("").size(), "Admin still manages inactive pharmacies");
        ctx.getUserService().logout();

        // Patient sees active pharmacy, NEVER inactive pharmacy
        Patient patient = (Patient) auth.login(SampleData.PATIENT_EMAIL, SampleData.PATIENT_PASSWORD);
        List<Pharmacy> visible = patientCtrl.searchPharmacies("");
        assertTrue(visible.stream().anyMatch(p -> p.getPharmacyId() == activePharm.getPharmacyId()));
        assertFalse(visible.stream().anyMatch(p -> p.getPharmacyId() == inactivePharm.getPharmacyId()));

        List<Pharmacy> byMed = ctx.getPharmacyService().findPharmaciesWithMedicine(stockedMed.getMedicineId());
        assertFalse(byMed.stream().anyMatch(p -> p.getPharmacyId() == inactivePharm.getPharmacyId()));
        assertFalse(ctx.getPharmacyService().checkMedicineAvailability(
                inactivePharm.getPharmacyId(), stockedMed.getMedicineId(), 1));

        // Selecting / viewing / adding from inactive pharmacy rejected
        assertThrows(ValidationException.class,
                () -> patientCtrl.searchPharmacyInventory(inactivePharm.getPharmacyId(), ""));
        assertThrows(ValidationException.class,
                () -> patientCtrl.addToCart(inactivePharm.getPharmacyId(), stockedMed.getMedicineId(), "1"));

        // Selecting active pharmacy then deactivating it before checkout blocks order creation
        patientCtrl.addToCart(activePharm.getPharmacyId(), activeMed.getMedicineId(), "1");
        ctx.getUserService().logout();
        auth.login(SampleData.ADMIN_EMAIL, SampleData.ADMIN_PASSWORD);
        adminOps.setPharmacyActive(activePharm.getPharmacyId(), false);
        ctx.getUserService().logout();

        auth.login(SampleData.PATIENT_EMAIL, SampleData.PATIENT_PASSWORD);
        assertThrows(ValidationException.class, () -> patientCtrl.placeOrderFromCart(false));
        assertThrows(ValidationException.class, () -> ctx.getPharmacyService().createOrder(
                patient.getId(), activePharm.getPharmacyId(), java.util.Map.of(activeMed.getMedicineId(), 1)));
    }

    @Test
    void medicalHistoryEmptyListsContainZeroItemsAndLocalizedPlaceholders() throws Exception {
        FxTestHelper.ensureToolkit();
        Path dataFile = tempDir.resolve("empty_history_ui.dat");
        AppContext ctx = AppContext.initialize(dataFile);
        new AuthController(ctx).login(SampleData.PATIENT2_EMAIL, SampleData.PATIENT_PASSWORD);
        PatientMedicalHistoryController ctrl = new PatientMedicalHistoryController(ctx);

        FxTestHelper.runOnFxThread(() -> {
            PatientMedicalHistoryView view = new PatientMedicalHistoryView(ctx, ctrl);
            assertTrue(view.getAllergiesTable().getItems().isEmpty());
            assertTrue(view.getDiseasesList().getItems().isEmpty());
            assertTrue(view.getSurgeriesList().getItems().isEmpty());
            assertTrue(view.getNotesList().getItems().isEmpty());

            String enPlaceholderText = extractPlaceholderText(view.getDiseasesList().getPlaceholder());
            assertTrue(enPlaceholderText.contains(ctx.tr("history.noDiseases")),
                    "Expected EN placeholder to contain " + ctx.tr("history.noDiseases") + " but was: " + enPlaceholderText);

            ctx.toggleLanguage();
            assertEquals(Language.AR, ctx.getLanguage());
            view.applyThemeAndText();
            String arPlaceholderText = extractPlaceholderText(view.getDiseasesList().getPlaceholder());
            assertTrue(arPlaceholderText.contains(ctx.tr("history.noDiseases")),
                    "Expected AR placeholder to contain " + ctx.tr("history.noDiseases") + " but was: " + arPlaceholderText);
            assertTrue(view.getDiseasesList().getItems().isEmpty());
        });
    }

    private static String extractPlaceholderText(Node placeholder) {
        if (placeholder instanceof Label lbl) {
            return lbl.getText();
        }
        if (placeholder instanceof Parent parent) {
            StringBuilder sb = new StringBuilder();
            for (Node child : parent.getChildrenUnmodifiable()) {
                sb.append(extractPlaceholderText(child)).append(' ');
            }
            return sb.toString().trim();
        }
        return "";
    }

    @Test
    void passwordOperationsAndMedicalRecordEditsGenerateSecretFreeAuditLogs() throws Exception {
        Path dataFile = tempDir.resolve("audit_fix.dat");
        AppContext ctx = AppContext.initialize(dataFile);
        AuthController auth = new AuthController(ctx);

        // Patient password change + forgot-password reset
        Patient pat = (Patient) auth.login(SampleData.PATIENT_EMAIL, SampleData.PATIENT_PASSWORD);
        ctx.getUserService().changePassword(pat.getId(), SampleData.PATIENT_PASSWORD, "UpdatedSecret99");
        ctx.getUserService().logout();
        auth.resetForgottenPassword(SampleData.PATIENT_EMAIL, pat.getPhone(), "ResetSecret88", "ResetSecret88");

        // Doctor medical record CRUD
        auth.login(SampleData.DOCTOR_EMAIL, SampleData.DOCTOR_PASSWORD);
        String sensitiveNote = "CONFIDENTIAL_CLINICAL_NOTE_XYZ";
        String sensitiveDisease = "CONFIDENTIAL_DIAGNOSIS_ABC";
        String sensitiveAllergen = "SECRET_ALLERGEN_DEF";
        ctx.getMedicalRecordService().addDisease(pat.getId(), sensitiveDisease);
        ctx.getMedicalRecordService().updateDisease(pat.getId(),
                ctx.getMedicalRecordService().getHistory(pat.getId()).getPreviousDiseases().size() - 1,
                sensitiveDisease + "_2");
        ctx.getMedicalRecordService().removeDisease(pat.getId(), sensitiveDisease + "_2");
        Allergy allergy = ctx.getMedicalRecordService().addAllergy(pat.getId(), sensitiveAllergen, "Hives", "MILD");
        ctx.getMedicalRecordService().updateAllergy(pat.getId(), allergy.getAllergyId(), "Severe Hives", "MODERATE");
        ctx.getMedicalRecordService().removeAllergy(pat.getId(), allergy.getAllergyId());
        ctx.getMedicalRecordService().addSurgery(pat.getId(), "PRIVATE_SURGERY_GHI");
        ctx.getMedicalRecordService().addMedicalNote(pat.getId(), sensitiveNote);
        int noteIdx = ctx.getMedicalRecordService().getHistory(pat.getId()).getMedicalNotes().size() - 1;
        ctx.getMedicalRecordService().updateMedicalNote(pat.getId(), noteIdx, sensitiveNote + "_2");
        ctx.getMedicalRecordService().removeMedicalNote(pat.getId(), noteIdx);
        ctx.getUserService().logout();

        // Admin inspects audit log
        auth.login(SampleData.ADMIN_EMAIL, SampleData.ADMIN_PASSWORD);
        List<AuditEntry> entries = ctx.getAuditService().getAuditEntries();
        assertTrue(entries.stream().anyMatch(a -> a.getAction().equals("PASSWORD_CHANGE")));
        assertTrue(entries.stream().anyMatch(a -> a.getAction().equals("PASSWORD_RESET")));
        assertTrue(entries.stream().anyMatch(a -> a.getAction().equals("MEDICAL_CONDITION_ADD")));
        assertTrue(entries.stream().anyMatch(a -> a.getAction().equals("MEDICAL_CONDITION_UPDATE")));
        assertTrue(entries.stream().anyMatch(a -> a.getAction().equals("MEDICAL_CONDITION_REMOVE")));
        assertTrue(entries.stream().anyMatch(a -> a.getAction().equals("MEDICAL_ALLERGY_ADD")));
        assertTrue(entries.stream().anyMatch(a -> a.getAction().equals("MEDICAL_ALLERGY_UPDATE")));
        assertTrue(entries.stream().anyMatch(a -> a.getAction().equals("MEDICAL_ALLERGY_REMOVE")));
        assertTrue(entries.stream().anyMatch(a -> a.getAction().equals("MEDICAL_SURGERY_ADD")));
        assertTrue(entries.stream().anyMatch(a -> a.getAction().equals("MEDICAL_NOTE_ADD")));
        assertTrue(entries.stream().anyMatch(a -> a.getAction().equals("MEDICAL_NOTE_UPDATE")));
        assertTrue(entries.stream().anyMatch(a -> a.getAction().equals("MEDICAL_NOTE_REMOVE")));

        for (AuditEntry e : entries) {
            String d = e.getDetails();
            assertFalse(d.contains("UpdatedSecret99"));
            assertFalse(d.contains("ResetSecret88"));
            assertFalse(d.contains(sensitiveNote));
            assertFalse(d.contains(sensitiveDisease));
            assertFalse(d.contains(sensitiveAllergen));
            assertFalse(d.contains("PRIVATE_SURGERY_GHI"));
            assertFalse(d.contains(pat.getPasswordHash()));
        }
    }

    @Test
    void inactivePatientsExcludedFromPrescriptionBuilderAndRejectedAtServiceLayer() throws Exception {
        Path dataFile = tempDir.resolve("inactive_pat_rx.dat");
        AppContext ctx = AppContext.initialize(dataFile);
        AuthController auth = new AuthController(ctx);
        DoctorPrescriptionsController rxCtrl = new DoctorPrescriptionsController(ctx);
        DoctorPatientsController patCtrl = new DoctorPatientsController(ctx);

        Doctor doc = (Doctor) auth.login(SampleData.DOCTOR_EMAIL, SampleData.DOCTOR_PASSWORD);
        ctx.getUserService().logout();

        Patient pat2 = (Patient) auth.login(SampleData.PATIENT2_EMAIL, SampleData.PATIENT_PASSWORD);
        ctx.getAppointmentService().bookAppointment(
                pat2.getId(), doc.getId(), nextMonday(), LocalTime.of(10, 0), "Link patient 2");
        ctx.getUserService().logout();

        auth.login(SampleData.ADMIN_EMAIL, SampleData.ADMIN_PASSWORD);
        ctx.getUserService().deactivateUser(pat2.getId());
        ctx.getUserService().logout();

        auth.login(SampleData.DOCTOR_EMAIL, SampleData.DOCTOR_PASSWORD);
        // Doctor can still review historical patient workspace, but NOT select inactive patient for new Rx
        assertTrue(patCtrl.getAuthorizedPatients().stream().anyMatch(p -> p.getId() == pat2.getId()));
        assertFalse(rxCtrl.getAuthorizedPatients().stream().anyMatch(p -> p.getId() == pat2.getId()));

        Medicine med = rxCtrl.searchCatalog("").get(0);
        assertThrows(ValidationException.class, () -> rxCtrl.savePrescription(
                pat2.getId(), "Blocked", List.of(new DraftItem(med.getMedicineId(), "500mg", "Daily", 3, "")), true));
        assertThrows(ValidationException.class, () -> ctx.getPrescriptionService().createPrescription(
                doc.getId(), pat2.getId(), "Blocked"));
    }

    @Test
    void enterKeyExecutesSearchAcrossDoctorAndAdminViews() throws Exception {
        FxTestHelper.ensureToolkit();
        Path dataFile = tempDir.resolve("enter_search.dat");
        AppContext ctx = AppContext.initialize(dataFile);
        AuthController auth = new AuthController(ctx);
        NavigationManager nav = new NavigationManager(ctx);

        auth.login(SampleData.DOCTOR_EMAIL, SampleData.DOCTOR_PASSWORD);
        DoctorAppointmentsController docApptCtrl = new DoctorAppointmentsController(ctx);
        FxTestHelper.runOnFxThread(() -> {
            MainShellView shell = new MainShellView(ctx, nav);
            DoctorAppointmentsView docView = new DoctorAppointmentsView(ctx, docApptCtrl, shell);
            int total = docView.getApptsTableForTest().getItems().size();
            assertTrue(total >= 1);
            docView.getSearchFieldForTest().setText("NOMATCH_QUERY_XYZ");
            docView.getSearchFieldForTest().fireEvent(new ActionEvent());
            assertTrue(docView.getApptsTableForTest().getItems().isEmpty());
            docView.getSearchFieldForTest().clear();
            docView.getSearchFieldForTest().fireEvent(new ActionEvent());
            assertEquals(total, docView.getApptsTableForTest().getItems().size());
        });
        ctx.getUserService().logout();

        auth.login(SampleData.ADMIN_EMAIL, SampleData.ADMIN_PASSWORD);
        AdminUsersController uCtrl = new AdminUsersController(ctx);
        AdminDoctorsController dCtrl = new AdminDoctorsController(ctx);
        AdminPharmacyOperationsController oCtrl = new AdminPharmacyOperationsController(ctx);
        AdminCatalogController cCtrl = new AdminCatalogController(ctx);
        AdminGovernanceController gCtrl = new AdminGovernanceController(ctx);

        FxTestHelper.runOnFxThread(() -> {
            MainShellView shell = new MainShellView(ctx, nav);

            AdminUsersView uView = new AdminUsersView(ctx, uCtrl, shell);
            uView.getSearchFieldForTest().setText("Alex Patient");
            uView.getSearchFieldForTest().fireEvent(new ActionEvent());
            assertEquals(1, uView.getUsersTableForTest().getItems().size());

            AdminDoctorsView dView = new AdminDoctorsView(ctx, dCtrl, shell);
            dView.getSearchFieldForTest().setText("General Medicine");
            dView.getSearchFieldForTest().fireEvent(new ActionEvent());
            assertFalse(dView.getDoctorsTableForTest().getItems().isEmpty());

            AdminOrdersView ordView = new AdminOrdersView(ctx, oCtrl, shell);
            ordView.getSearchFieldForTest().setText("999999");
            ordView.getSearchFieldForTest().fireEvent(new ActionEvent());
            assertTrue(ordView.getOrdersTableForTest().getItems().isEmpty());

            AdminMedicinesView mView = new AdminMedicinesView(ctx, cCtrl, shell);
            mView.getSearchFieldForTest().setText("ParaCare");
            mView.getSearchFieldForTest().fireEvent(new ActionEvent());
            assertEquals(1, mView.getMedicinesTableForTest().getItems().size());

            AdminAuditView aView = new AdminAuditView(ctx, gCtrl);
            aView.getSearchFieldForTest().setText("ZZZ_NO_MATCH");
            aView.getSearchFieldForTest().fireEvent(new ActionEvent());
            assertTrue(aView.getAuditTableForTest().getItems().isEmpty());

            // Works in Arabic RTL mode too
            ctx.toggleLanguage();
            mView.applyThemeAndText();
            mView.getSearchFieldForTest().setText("IbuRelief");
            mView.getSearchFieldForTest().fireEvent(new ActionEvent());
            assertEquals(1, mView.getMedicinesTableForTest().getItems().size());
        });
    }

    @Test
    void backupRestoreEnforcesDirectoryExtensionRegularFileAndSymlinkValidation() throws Exception {
        Path dataFile = tempDir.resolve("backup_sec.dat");
        AppContext ctx = AppContext.initialize(dataFile);
        new AuthController(ctx).login(SampleData.ADMIN_EMAIL, SampleData.ADMIN_PASSWORD);

        BackupInfo validBackup = ctx.getBackupService().createBackup();
        Path backupDir = ctx.getBackupService().getBackupDirectory();

        // Valid backup inside backupDir succeeds
        assertNotNull(ctx.getBackupService().restoreBackup(validBackup.path()));

        // External file outside backup directory rejected
        Path externalDat = tempDir.resolve("outside.dat");
        Files.copy(validBackup.path(), externalDat);
        assertThrows(ValidationException.class, () -> ctx.getBackupService().restoreBackup(externalDat));

        // Path traversal rejected
        Path traversal = backupDir.resolve("../outside.dat");
        assertThrows(ValidationException.class, () -> ctx.getBackupService().restoreBackup(traversal));

        // Non-.dat extension rejected
        Path wrongExt = backupDir.resolve("not_a_backup.txt");
        Files.copy(validBackup.path(), wrongExt);
        assertThrows(ValidationException.class, () -> ctx.getBackupService().restoreBackup(wrongExt));

        // Directory rejected
        Path subDir = backupDir.resolve("subdir.dat");
        Files.createDirectories(subDir);
        assertThrows(ValidationException.class, () -> ctx.getBackupService().restoreBackup(subDir));

        // Symlink pointing outside backupDir rejected (where OS allows symlink creation)
        Path symlinkPath = backupDir.resolve("symlink_escape.dat");
        try {
            Files.createSymbolicLink(symlinkPath, externalDat);
            assertThrows(ValidationException.class, () -> ctx.getBackupService().restoreBackup(symlinkPath));
        } catch (UnsupportedOperationException | SecurityException | java.io.IOException symlinkNotPermitted) {
            // Windows without Developer Mode may disallow creating symlinks; handled gracefully.
        }
    }

    @Test
    void fullMultiRoleEndToEndJourneyAcrossRestartPersistsAndUpdatesAnalytics() throws Exception {
        Path dataFile = tempDir.resolve("e2e_journey.dat");
        AppContext ctx = AppContext.initialize(dataFile);
        AuthController auth = new AuthController(ctx);
        LocalDate apptDate = nextMonday();

        // 1-3: Patient registers/authenticates and books an appointment
        Patient pat = (Patient) auth.login(SampleData.PATIENT2_EMAIL, SampleData.PATIENT_PASSWORD);
        PatientAppointmentsController patAppt = new PatientAppointmentsController(ctx);
        Doctor doc = patAppt.searchDoctors("General Medicine").get(0);
        LocalTime freeSlot = patAppt.getAvailableSlots(doc.getId(), apptDate).get(0);
        Appointment booked = patAppt.bookAppointment(doc.getId(), apptDate, freeSlot, "E2E consultation");
        assertEquals(AppointmentStatus.PENDING, booked.getStatus());
        ctx.getUserService().logout();

        // 4-10: Doctor sees appointment, confirms it, updates medical records, prescribes medicine
        auth.login(SampleData.DOCTOR_EMAIL, SampleData.DOCTOR_PASSWORD);
        DoctorAppointmentsController docAppt = new DoctorAppointmentsController(ctx);
        assertTrue(docAppt.getAppointments("", apptDate, AppointmentStatus.PENDING).stream()
                .anyMatch(a -> a.getAppointmentId() == booked.getAppointmentId()));
        docAppt.confirmAppointment(booked.getAppointmentId());

        DoctorPatientsController docPat = new DoctorPatientsController(ctx);
        assertTrue(docPat.getAuthorizedPatients().stream().anyMatch(p -> p.getId() == pat.getId()));
        docPat.addDisease(pat.getId(), "E2E Mild Fever");
        docPat.addMedicalNote(pat.getId(), "E2E clinical assessment saved");

        DoctorPrescriptionsController docRx = new DoctorPrescriptionsController(ctx);
        Medicine med = docRx.searchCatalog("ParaCare").get(0);
        Prescription savedRx = docRx.savePrescription(
                pat.getId(), "E2E prescription",
                List.of(new DraftItem(med.getMedicineId(), "500 mg", "Twice daily", 5, "After meal")),
                false);
        assertEquals(1, savedRx.getTotalItems());
        ctx.getUserService().logout();

        // 11-13: Patient views updated record & prescription and creates medication reminder
        auth.login(SampleData.PATIENT2_EMAIL, SampleData.PATIENT_PASSWORD);
        MedicalHistory patHist = new PatientMedicalHistoryController(ctx).getMyMedicalHistory();
        assertTrue(patHist.getPreviousDiseases().contains("E2E Mild Fever"));
        PatientPrescriptionsController patRx = new PatientPrescriptionsController(ctx);
        Prescription visibleRx = patRx.getMyPrescriptions(PatientPrescriptionsController.StatusFilter.ALL).stream()
                .filter(p -> p.getPrescriptionId() == savedRx.getPrescriptionId())
                .findFirst().orElseThrow();
        MedicationReminder reminder = patRx.createReminder(
                visibleRx.getPrescriptionId(),
                visibleRx.getItems().get(0).getItemId(),
                "09:00", apptDate, apptDate.plusDays(4));
        assertTrue(reminder.isActive());
        ctx.getUserService().logout();

        // 14-16: Admin manages catalog & inventory
        auth.login(SampleData.ADMIN_EMAIL, SampleData.ADMIN_PASSWORD);
        AdminCatalogController catCtrl = new AdminCatalogController(ctx);
        Medicine newMed = catCtrl.addMedicine("E2ECaps 100", "Sample product", "1 cap daily",
                "Paracetamol", "Fever", "Mild nausea", "Educational sample");
        AdminPharmacyOperationsController ops = new AdminPharmacyOperationsController(ctx);
        Pharmacy pharm = ops.getAllPharmacies().get(0);
        ops.saveInventoryLine(pharm.getPharmacyId(), newMed.getMedicineId(), 12, new BigDecimal("7.50"), 2);
        ctx.getUserService().logout();

        // 17-21: Patient selects active pharmacy, orders medicine, simulates payment -> stock deducted
        auth.login(SampleData.PATIENT2_EMAIL, SampleData.PATIENT_PASSWORD);
        PatientPharmacyController patPharm = new PatientPharmacyController(ctx);
        patPharm.addToCart(pharm.getPharmacyId(), newMed.getMedicineId(), "2");
        Order order = patPharm.placeOrderFromCart(true);
        PaymentResult payResult = patPharm.payOrderSimulatedCard(
                order.getOrderId(), "E2E Patient", DemoCardScenario.APPROVED);
        assertTrue(payResult.isSuccess());
        assertEquals(OrderStatus.PROCESSING, order.getStatus());
        ctx.getUserService().logout();

        // 22-25: Admin verifies order, completes it, checks analytics & persisted restart
        auth.login(SampleData.ADMIN_EMAIL, SampleData.ADMIN_PASSWORD);
        assertFalse(ops.searchOrders(String.valueOf(order.getOrderId()), OrderStatus.PROCESSING, null).isEmpty());
        Order completed = ops.completeOrder(order.getOrderId());
        assertEquals(OrderStatus.COMPLETED, completed.getStatus());
        assertEquals(10, pharm.searchMedicine(newMed.getMedicineId()).orElseThrow().getQuantity());

        AdminGovernanceController gov = new AdminGovernanceController(ctx);
        AnalyticsSnapshot snap = gov.loadAnalytics(null, null);
        assertEquals(1, snap.paidOrdersCount());
        assertEquals(new BigDecimal("15.00"), snap.totalPaidRevenue());
        assertTrue(snap.topMedicines().stream()
                .anyMatch(m -> m.medicineId() == newMed.getMedicineId() && m.totalUnitsOrdered() == 2));

        // Restart persistence verification
        AppContext restarted = AppContext.initialize(dataFile);
        new AuthController(restarted).login(SampleData.ADMIN_EMAIL, SampleData.ADMIN_PASSWORD);
        AnalyticsSnapshot reloadedSnap = new AdminGovernanceController(restarted).loadAnalytics(null, null);
        assertEquals(new BigDecimal("15.00"), reloadedSnap.totalPaidRevenue());
    }
}
