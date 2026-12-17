package com.pharmaguide360;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pharmaguide360.appointments.Appointment;
import com.pharmaguide360.appointments.AppointmentStatus;
import com.pharmaguide360.appointments.DoctorSchedule;
import com.pharmaguide360.exceptions.AppointmentConflictException;
import com.pharmaguide360.exceptions.UnauthorizedException;
import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.gui.controllers.AuthController;
import com.pharmaguide360.gui.controllers.DashboardController;
import com.pharmaguide360.gui.controllers.DashboardController.DoctorDashboardData;
import com.pharmaguide360.gui.controllers.DashboardController.DoctorDashboardMetrics;
import com.pharmaguide360.gui.controllers.DoctorAppointmentsController;
import com.pharmaguide360.gui.controllers.DoctorPatientsController;
import com.pharmaguide360.gui.controllers.DoctorPatientsController.PatientWorkspaceData;
import com.pharmaguide360.gui.controllers.DoctorPrescriptionsController;
import com.pharmaguide360.gui.controllers.DoctorScheduleController;
import com.pharmaguide360.gui.navigation.NavigationManager;
import com.pharmaguide360.gui.navigation.ScreenId;
import com.pharmaguide360.gui.theme.Language;
import com.pharmaguide360.gui.theme.ThemeMode;
import com.pharmaguide360.gui.views.DoctorAppointmentsView;
import com.pharmaguide360.gui.views.DoctorDashboardView;
import com.pharmaguide360.gui.views.DoctorPatientsView;
import com.pharmaguide360.gui.views.DoctorPrescriptionsView;
import com.pharmaguide360.gui.views.DoctorScheduleView;
import com.pharmaguide360.gui.views.MainShellView;
import com.pharmaguide360.intelligence.AlertCategory;
import com.pharmaguide360.intelligence.SafetyAlert;
import com.pharmaguide360.intelligence.SafetyReport;
import com.pharmaguide360.medical.Allergy;
import com.pharmaguide360.medicines.Medicine;
import com.pharmaguide360.prescriptions.Prescription;
import com.pharmaguide360.services.PrescriptionService.DraftItem;
import com.pharmaguide360.storage.SampleData;
import com.pharmaguide360.users.Doctor;
import com.pharmaguide360.users.Patient;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.EnumSet;
import java.util.List;
import javafx.geometry.NodeOrientation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class Phase4CTest {
    @TempDir
    Path tempDir;

    private static LocalDate nextMonday() {
        return LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.MONDAY));
    }

    private Doctor createSecondDoctor(AppContext ctx, String email) throws Exception {
        ctx.getUserService().login(SampleData.ADMIN_EMAIL, SampleData.ADMIN_PASSWORD);
        Doctor secondDoctor = ctx.getUserService().registerDoctor(
                "Dr. Second", email, "StrongPass!1", "+962799998888",
                "Cardiology", 8, new BigDecimal("40.00"));
        ctx.save();
        ctx.getUserService().logout();
        return secondDoctor;
    }

    private Patient loginSamplePatient(AppContext ctx) {
        return (Patient) new AuthController(ctx).login(SampleData.PATIENT_EMAIL, SampleData.PATIENT_PASSWORD);
    }

    private Doctor loginSampleDoctor(AppContext ctx) {
        return (Doctor) new AuthController(ctx).login(SampleData.DOCTOR_EMAIL, SampleData.DOCTOR_PASSWORD);
    }

    @Test
    void doctorDashboardMetricsAndRoleNavigationIsolation() throws Exception {
        Path dataFile = tempDir.resolve("doc_dash.dat");
        AppContext ctx = AppContext.initialize(dataFile);
        AuthController auth = new AuthController(ctx);
        NavigationManager nav = new NavigationManager(ctx);
        DashboardController dash = new DashboardController(ctx);

        // Unauthenticated cannot open doctor screens
        assertThrows(UnauthorizedException.class, () -> nav.navigateTo(ScreenId.DOCTOR_DASHBOARD));
        assertThrows(UnauthorizedException.class, () -> nav.navigateTo(ScreenId.DOCTOR_SCHEDULE));
        assertThrows(UnauthorizedException.class, () -> nav.navigateTo(ScreenId.DOCTOR_APPOINTMENTS));
        assertThrows(UnauthorizedException.class, () -> nav.navigateTo(ScreenId.DOCTOR_PATIENTS));
        assertThrows(UnauthorizedException.class, () -> nav.navigateTo(ScreenId.DOCTOR_PRESCRIPTIONS));

        // Patient cannot access doctor screens or doctor dashboard data
        auth.login(SampleData.PATIENT_EMAIL, SampleData.PATIENT_PASSWORD);
        assertThrows(UnauthorizedException.class, () -> nav.navigateTo(ScreenId.DOCTOR_SCHEDULE));
        assertThrows(UnauthorizedException.class, dash::loadDoctorDashboard);
        ctx.getUserService().logout();

        // Sample doctor sees real data
        auth.login(SampleData.DOCTOR_EMAIL, SampleData.DOCTOR_PASSWORD);
        DoctorDashboardData data = dash.loadDoctorDashboard();
        DoctorDashboardMetrics metrics = dash.loadDoctorMetrics(data);
        assertFalse(data.appointments().isEmpty());
        assertTrue(metrics.authorizedPatientCount() >= 1);
        ctx.getUserService().logout();

        // Second doctor with no appointments gets empty state & 0 patients
        createSecondDoctor(ctx, "doctor2@clinic.com");
        auth.login("doctor2@clinic.com", "StrongPass!1");
        DoctorDashboardData emptyData = dash.loadDoctorDashboard();
        DoctorDashboardMetrics emptyMetrics = dash.loadDoctorMetrics(emptyData);
        assertTrue(emptyData.appointments().isEmpty());
        assertTrue(emptyData.prescriptions().isEmpty());
        assertEquals(0, emptyMetrics.authorizedPatientCount());
        assertEquals(0, emptyMetrics.todayCount());
        assertEquals(0, emptyMetrics.upcomingCount());
    }

    @Test
    void doctorSchedulePeriodsValidationConflictAndCrossDoctorSecurity() throws Exception {
        Path dataFile = tempDir.resolve("doc_sched.dat");
        AppContext ctx = AppContext.initialize(dataFile);
        AuthController auth = new AuthController(ctx);
        DoctorScheduleController schedCtrl = new DoctorScheduleController(ctx);

        Doctor secondDoctor = createSecondDoctor(ctx, "sched2@clinic.com");

        // Register a clean doctor to test period CRUD cleanly
        auth.login(SampleData.DOCTOR_EMAIL, SampleData.DOCTOR_PASSWORD);
        int initialPeriods = schedCtrl.loadWorkingPeriods().size();
        assertTrue(initialPeriods >= 1);

        // Add non-overlapping evening period on Monday & Wednesday
        schedCtrl.addWorkingPeriod(
                EnumSet.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY),
                LocalTime.of(18, 0), LocalTime.of(20, 0), 30);
        assertEquals(initialPeriods + 1, schedCtrl.loadWorkingPeriods().size());

        // Overlapping period on Monday must be rejected
        assertThrows(ValidationException.class, () -> schedCtrl.addWorkingPeriod(
                EnumSet.of(DayOfWeek.MONDAY),
                LocalTime.of(16, 0), LocalTime.of(18, 30), 30));

        // Invalid time range & slot duration must be rejected
        assertThrows(ValidationException.class, () -> schedCtrl.addWorkingPeriod(
                EnumSet.of(DayOfWeek.SATURDAY), LocalTime.of(14, 0), LocalTime.of(12, 0), 30));
        assertThrows(ValidationException.class, () -> schedCtrl.addWorkingPeriod(
                EnumSet.of(DayOfWeek.SATURDAY), LocalTime.of(10, 0), LocalTime.of(12, 0), 2));

        // Available slots on next Monday include evening 18:00 but NOT gap 17:30
        Doctor doc = schedCtrl.requireCurrentDoctor();
        LocalDate monday = nextMonday();
        List<LocalTime> slots = ctx.getAppointmentService().getAvailableSlots(doc.getId(), monday);
        assertTrue(slots.contains(LocalTime.of(18, 0)));
        assertFalse(slots.contains(LocalTime.of(17, 30)));

        // Cross-doctor schedule edit rejected by AppointmentService
        assertThrows(UnauthorizedException.class, () -> ctx.getAppointmentService().addDoctorWorkingPeriod(
                secondDoctor.getId(), EnumSet.of(DayOfWeek.SATURDAY),
                LocalTime.of(9, 0), LocalTime.of(12, 0), 30));
        assertThrows(UnauthorizedException.class, () -> ctx.getAppointmentService().updateDoctorWorkingPeriod(
                secondDoctor.getId(), 0, EnumSet.of(DayOfWeek.MONDAY),
                LocalTime.of(9, 0), LocalTime.of(12, 0), 30));
        assertThrows(UnauthorizedException.class, () -> ctx.getAppointmentService().removeDoctorWorkingPeriod(
                secondDoctor.getId(), 0));

        // Update then remove the evening period (index 1, after 09:00-17:00)
        schedCtrl.updateWorkingPeriod(1, EnumSet.of(DayOfWeek.WEDNESDAY),
                LocalTime.of(18, 30), LocalTime.of(20, 30), 30);
        assertEquals(LocalTime.of(18, 30), schedCtrl.loadWorkingPeriods().get(1).getStartTime());
        schedCtrl.removeWorkingPeriod(1);
        assertEquals(initialPeriods, schedCtrl.loadWorkingPeriods().size());

        // Cannot remove the only remaining period
        assertThrows(ValidationException.class, () -> schedCtrl.removeWorkingPeriod(0));

        // Cannot change schedule if active upcoming appointment would be orphaned
        ctx.getUserService().logout();
        Patient samplePatient = loginSamplePatient(ctx);
        Appointment booked = ctx.getAppointmentService().bookAppointment(
                samplePatient.getId(), doc.getId(), monday, LocalTime.of(9, 30), "Schedule lock check");
        ctx.getUserService().logout();

        auth.login(SampleData.DOCTOR_EMAIL, SampleData.DOCTOR_PASSWORD);
        assertThrows(ValidationException.class, () -> schedCtrl.updateWorkingPeriod(
                0, EnumSet.of(DayOfWeek.TUESDAY), LocalTime.of(14, 0), LocalTime.of(17, 0), 30));
        assertEquals(AppointmentStatus.PENDING, booked.getStatus());
    }

    @Test
    void doctorAppointmentLifecycleRescheduleConflictAndCrossDoctorIsolation() throws Exception {
        Path dataFile = tempDir.resolve("doc_appt.dat");
        AppContext ctx = AppContext.initialize(dataFile);
        AuthController auth = new AuthController(ctx);
        DoctorAppointmentsController apptCtrl = new DoctorAppointmentsController(ctx);

        Doctor doc1 = loginSampleDoctor(ctx);
        ctx.getUserService().logout();
        Doctor doc2 = createSecondDoctor(ctx, "appt2@clinic.com");
        Patient pat1 = loginSamplePatient(ctx);
        ctx.getUserService().logout();
        Patient pat2 = ctx.getUserService().registerPatient(
                "Second Patient", "pat2@clinic.com", "StrongPass!1", "+962791112233",
                LocalDate.of(1995, 4, 10), "Female", "Amman");
        ctx.save();

        LocalDate monday = nextMonday();
        auth.login(SampleData.PATIENT_EMAIL, SampleData.PATIENT_PASSWORD);
        Appointment a1 = ctx.getAppointmentService().bookAppointment(
                pat1.getId(), doc1.getId(), monday, LocalTime.of(10, 0), "Checkup A1");
        ctx.getUserService().logout();

        auth.login("pat2@clinic.com", "StrongPass!1");
        Appointment a2 = ctx.getAppointmentService().bookAppointment(
                pat2.getId(), doc1.getId(), monday, LocalTime.of(11, 0), "Checkup A2");
        ctx.getUserService().logout();

        // Cross-doctor cannot view, confirm, complete, cancel, or reschedule doc1's appointments
        auth.login("appt2@clinic.com", "StrongPass!1");
        assertTrue(apptCtrl.getAppointments("", null, null).isEmpty());
        assertThrows(UnauthorizedException.class, () -> apptCtrl.confirmAppointment(a1.getAppointmentId()));
        assertThrows(UnauthorizedException.class, () -> apptCtrl.completeAppointment(a1.getAppointmentId()));
        assertThrows(UnauthorizedException.class, () -> apptCtrl.cancelAppointment(a1.getAppointmentId()));
        assertThrows(UnauthorizedException.class,
                () -> apptCtrl.rescheduleAppointment(a1.getAppointmentId(), monday, LocalTime.of(12, 0)));
        ctx.getUserService().logout();

        // Doctor 1 filters, reschedules (with conflict check), confirms, and completes
        auth.login(SampleData.DOCTOR_EMAIL, SampleData.DOCTOR_PASSWORD);
        assertEquals(1, apptCtrl.getAppointments("Second Patient", monday, AppointmentStatus.PENDING).size());

        // Rescheduling a1 onto a2's booked slot must throw AppointmentConflictException
        assertThrows(AppointmentConflictException.class,
                () -> apptCtrl.rescheduleAppointment(a1.getAppointmentId(), monday, LocalTime.of(11, 0)));

        Appointment rescheduled = apptCtrl.rescheduleAppointment(
                a1.getAppointmentId(), monday, LocalTime.of(11, 30));
        assertEquals(LocalTime.of(11, 30), rescheduled.getTime());

        assertEquals(AppointmentStatus.CONFIRMED, apptCtrl.confirmAppointment(a1.getAppointmentId()).getStatus());
        assertEquals(AppointmentStatus.COMPLETED, apptCtrl.completeAppointment(a1.getAppointmentId()).getStatus());
        assertEquals(AppointmentStatus.CANCELLED, apptCtrl.cancelAppointment(a2.getAppointmentId()).getStatus());
        assertNotNull(doc2);
    }

    @Test
    void doctorPatientWorkspaceMedicalRecordsAndAuthorization() throws Exception {
        Path dataFile = tempDir.resolve("doc_records.dat");
        AppContext ctx = AppContext.initialize(dataFile);
        AuthController auth = new AuthController(ctx);
        DoctorPatientsController patCtrl = new DoctorPatientsController(ctx);

        Patient unrelatedPatient = ctx.getUserService().registerPatient(
                "Unrelated Patient", "unrelated@clinic.com", "StrongPass!1", "+962792223344",
                LocalDate.of(1992, 6, 1), "Male", "Irbid");
        Doctor doc2 = createSecondDoctor(ctx, "records2@clinic.com");
        ctx.save();

        // Patient cannot call doctor clinical modification APIs
        auth.login(SampleData.PATIENT_EMAIL, SampleData.PATIENT_PASSWORD);
        Patient samplePatient = (Patient) ctx.getSessionContext().getCurrentUser();
        assertThrows(UnauthorizedException.class,
                () -> ctx.getMedicalRecordService().addMedicalNote(samplePatient.getId(), "Self note"));
        assertThrows(UnauthorizedException.class,
                () -> ctx.getMedicalRecordService().addDisease(samplePatient.getId(), "Self disease"));
        ctx.getUserService().logout();

        // Second doctor (no appointments with samplePatient) cannot view/modify samplePatient
        auth.login("records2@clinic.com", "StrongPass!1");
        assertTrue(patCtrl.getAuthorizedPatients().isEmpty());
        assertThrows(UnauthorizedException.class, () -> patCtrl.loadPatientWorkspace(samplePatient.getId()));
        assertThrows(UnauthorizedException.class, () -> patCtrl.addMedicalNote(samplePatient.getId(), "Unauthorized"));
        ctx.getUserService().logout();

        // Sample doctor sees samplePatient, NOT unrelatedPatient
        auth.login(SampleData.DOCTOR_EMAIL, SampleData.DOCTOR_PASSWORD);
        List<Patient> authorized = patCtrl.getAuthorizedPatients();
        assertTrue(authorized.stream().anyMatch(p -> p.getId() == samplePatient.getId()));
        assertFalse(authorized.stream().anyMatch(p -> p.getId() == unrelatedPatient.getId()));
        assertThrows(UnauthorizedException.class, () -> patCtrl.loadPatientWorkspace(unrelatedPatient.getId()));

        PatientWorkspaceData before = patCtrl.loadPatientWorkspace(samplePatient.getId());
        int initialNotes = before.history().getMedicalNotes().size();
        int initialDiseases = before.history().getPreviousDiseases().size();

        // Add & update condition, add & update clinical note, add/update/remove allergy, add surgery
        patCtrl.addDisease(samplePatient.getId(), "Seasonal Rhinitis");
        patCtrl.updateDisease(samplePatient.getId(), initialDiseases, "Chronic Rhinitis");
        patCtrl.addMedicalNote(samplePatient.getId(), "Initial assessment complete.");
        patCtrl.updateMedicalNote(samplePatient.getId(), initialNotes, "Follow-up assessment updated.");
        Allergy addedAllergy = patCtrl.addAllergy(samplePatient.getId(), "Sulfa", "Hives", "MILD");
        patCtrl.updateAllergy(samplePatient.getId(), addedAllergy.getAllergyId(), "Severe Hives", "MODERATE");
        patCtrl.addSurgery(samplePatient.getId(), "Appendectomy (2018)");

        // Blank input validation
        assertThrows(ValidationException.class, () -> patCtrl.addMedicalNote(samplePatient.getId(), "   "));
        assertThrows(ValidationException.class, () -> patCtrl.addDisease(samplePatient.getId(), ""));

        // Persistence across restart
        AppContext restarted = AppContext.initialize(dataFile);
        new AuthController(restarted).login(SampleData.DOCTOR_EMAIL, SampleData.DOCTOR_PASSWORD);
        PatientWorkspaceData reloaded = new DoctorPatientsController(restarted).loadPatientWorkspace(samplePatient.getId());
        assertTrue(reloaded.history().getPreviousDiseases().contains("Chronic Rhinitis"));
        assertTrue(reloaded.history().getMedicalNotes().contains("Follow-up assessment updated."));
        assertTrue(reloaded.history().getPreviousSurgeries().contains("Appendectomy (2018)"));
        assertTrue(reloaded.history().getAllergies().stream()
                .anyMatch(a -> a.getAllergenName().equals("Sulfa") && a.getSeverity().equals("MODERATE")));

        new DoctorPatientsController(restarted).removeAllergy(samplePatient.getId(), addedAllergy.getAllergyId());
        new DoctorPatientsController(restarted).removeDisease(samplePatient.getId(), "Chronic Rhinitis");
        new DoctorPatientsController(restarted).removeMedicalNote(samplePatient.getId(), initialNotes);
        assertNotNull(doc2);
    }

    @Test
    void prescriptionBuilderAndPreSaveSafetyChecksAndRestartPersistence() throws Exception {
        Path dataFile = tempDir.resolve("doc_rx.dat");
        AppContext ctx = AppContext.initialize(dataFile);
        AuthController auth = new AuthController(ctx);
        DoctorPrescriptionsController rxCtrl = new DoctorPrescriptionsController(ctx);

        Patient unrelatedPatient = ctx.getUserService().registerPatient(
                "No Appt Patient", "noappt@clinic.com", "StrongPass!1", "+962793334455",
                LocalDate.of(1988, 9, 12), "Female", "Zarqa");
        ctx.save();

        // Patient cannot create prescriptions
        Patient samplePatient = loginSamplePatient(ctx);
        ctx.getUserService().logout();
        Doctor sampleDoctor = loginSampleDoctor(ctx);
        ctx.getUserService().logout();
        auth.login(SampleData.PATIENT_EMAIL, SampleData.PATIENT_PASSWORD);
        assertThrows(UnauthorizedException.class, () -> ctx.getPrescriptionService().createPrescriptionWithItems(
                sampleDoctor.getId(), samplePatient.getId(), "Fake",
                List.of(new DraftItem(1, "500 mg", "Daily", 5, "")), true));
        ctx.getUserService().logout();

        auth.login(SampleData.DOCTOR_EMAIL, SampleData.DOCTOR_PASSWORD);
        List<Medicine> meds = rxCtrl.searchCatalog("");
        Medicine paraCare = meds.stream().filter(m -> m.getName().contains("ParaCare")).findFirst().orElseThrow();
        Medicine feverEase = meds.stream().filter(m -> m.getName().contains("FeverEase")).findFirst().orElseThrow();
        Medicine amoxil = meds.stream().filter(m -> m.getName().contains("AmoxiCare")).findFirst().orElseThrow();
        Medicine ibuRelief = meds.stream().filter(m -> m.getName().contains("IbuRelief")).findFirst().orElseThrow();
        Medicine aspiroLow = meds.stream().filter(m -> m.getName().contains("AspiroLow")).findFirst().orElseThrow();

        ctx.getMedicalRecordService().addAllergy(samplePatient.getId(), "Amoxicillin", "Rash", "MODERATE");

        // Unrelated patient rejected
        assertThrows(UnauthorizedException.class, () -> rxCtrl.savePrescription(
                unrelatedPatient.getId(), "Unauthorized",
                List.of(new DraftItem(paraCare.getMedicineId(), "500 mg", "Daily", 3, "")), true));

        // Validation: invalid duration / blank dosage rejected
        assertThrows(ValidationException.class, () -> new DraftItem(paraCare.getMedicineId(), "", "Daily", 3, ""));
        assertThrows(ValidationException.class, () -> new DraftItem(paraCare.getMedicineId(), "500mg", "Daily", 0, ""));

        // Safety checks detect allergy, duplicate active ingredient, and recorded drug interaction with rule sources
        SafetyReport multiAlertReport = rxCtrl.evaluateDraftSafety(
                samplePatient.getId(),
                List.of(amoxil.getMedicineId(), paraCare.getMedicineId(),
                        feverEase.getMedicineId(), ibuRelief.getMedicineId(), aspiroLow.getMedicineId()));
        assertTrue(multiAlertReport.hasAlerts());
        assertTrue(multiAlertReport.getAlerts().stream()
                .anyMatch(a -> a.getCategory() == AlertCategory.ALLERGY_MATCH && !a.getRuleSource().isBlank()));
        assertTrue(multiAlertReport.getAlerts().stream()
                .anyMatch(a -> a.getCategory() == AlertCategory.DUPLICATE_INGREDIENT && !a.getRuleSource().isBlank()));
        assertTrue(multiAlertReport.getAlerts().stream()
                .anyMatch(a -> a.getCategory() == AlertCategory.DRUG_INTERACTION && !a.getRuleSource().isBlank()));
        for (SafetyAlert alert : multiAlertReport.getAlerts()) {
            assertFalse(alert.getRuleSource().isBlank());
        }

        // Saving with unacknowledged alerts must fail; acknowledging allows save
        List<DraftItem> itemsWithAlerts = List.of(
                new DraftItem(paraCare.getMedicineId(), "500 mg", "Every 8h", 5, "After food"),
                new DraftItem(feverEase.getMedicineId(), "1 tablet", "As needed", 3, "Avoid exceeding max dose"));
        assertThrows(ValidationException.class, () -> rxCtrl.savePrescription(
                samplePatient.getId(), "Needs ack", itemsWithAlerts, false));

        Prescription savedWithAck = rxCtrl.savePrescription(
                samplePatient.getId(), "Verified clinical override", itemsWithAlerts, true);
        assertEquals(2, savedWithAck.getTotalItems());
        assertEquals(sampleDoctor.getId(), savedWithAck.getDoctorId());
        assertEquals(samplePatient.getId(), savedWithAck.getPatientId());

        // Single safe medicine with no matching stored rule saves without requiring warning ack
        SafetyReport clearReport = rxCtrl.evaluateDraftSafety(
                samplePatient.getId(), List.of(paraCare.getMedicineId()));
        assertFalse(clearReport.hasAlerts());
        assertTrue(clearReport.getDisclaimer().contains("NOT medically validated"));

        Prescription savedClean = rxCtrl.savePrescription(
                samplePatient.getId(), "Routine analgesic",
                List.of(new DraftItem(paraCare.getMedicineId(), "500 mg", "Twice daily", 4, "With water")),
                false);

        // Verify persistence after restart
        AppContext restarted = AppContext.initialize(dataFile);
        new AuthController(restarted).login(SampleData.DOCTOR_EMAIL, SampleData.DOCTOR_PASSWORD);
        List<Prescription> issued = new DoctorPrescriptionsController(restarted).getIssuedPrescriptions();
        assertTrue(issued.stream().anyMatch(p -> p.getPrescriptionId() == savedWithAck.getPrescriptionId()
                && p.getTotalItems() == 2));
        assertTrue(issued.stream().anyMatch(p -> p.getPrescriptionId() == savedClean.getPrescriptionId()));
    }

    @Test
    void javaFxDoctorViewsExecuteWorkflowsAndSupportThemesAndRtl() throws Exception {
        FxTestHelper.ensureToolkit();
        Path dataFile = tempDir.resolve("doc_fx.dat");
        AppContext ctx = AppContext.initialize(dataFile);
        AuthController auth = new AuthController(ctx);
        auth.login(SampleData.DOCTOR_EMAIL, SampleData.DOCTOR_PASSWORD);

        NavigationManager nav = new NavigationManager(ctx);
        DashboardController dashCtrl = new DashboardController(ctx);
        DoctorScheduleController schedCtrl = new DoctorScheduleController(ctx);
        DoctorAppointmentsController apptCtrl = new DoctorAppointmentsController(ctx);
        DoctorPatientsController patCtrl = new DoctorPatientsController(ctx);
        DoctorPrescriptionsController rxCtrl = new DoctorPrescriptionsController(ctx);

        FxTestHelper.runOnFxThread(() -> {
            MainShellView shell = new MainShellView(ctx, nav);

            DoctorDashboardView dashView = new DoctorDashboardView(ctx, dashCtrl, shell, nav);
            assertEquals(8, dashView.getStatsRowForTest().getChildren().size());

            // Schedule view add period through UI controls
            DoctorScheduleView schedView = new DoctorScheduleView(ctx, schedCtrl, shell);
            int beforeCount = schedView.getPeriodsTableForTest().getItems().size();
            schedView.getDayCheckBoxesForTest().get(DayOfWeek.SATURDAY).setSelected(true);
            schedView.getStartFieldForTest().setText("10:00");
            schedView.getEndFieldForTest().setText("12:00");
            schedView.getSlotFieldForTest().setText("30");
            schedView.getAddBtnForTest().fire();
            assertEquals(beforeCount + 1, schedView.getPeriodsTableForTest().getItems().size());

            // Appointments view loads doctor appointments
            DoctorAppointmentsView apptView = new DoctorAppointmentsView(ctx, apptCtrl, shell);
            assertFalse(apptView.getApptsTableForTest().getItems().isEmpty());
            apptView.getApptsTableForTest().getSelectionModel().selectFirst();

            // Patient workspace view adds condition & clinical note via UI
            DoctorPatientsView patView = new DoctorPatientsView(ctx, patCtrl, shell);
            assertFalse(patView.getPatientsListForTest().getItems().isEmpty());
            patView.getConditionFieldForTest().setText("FX Verified Condition");
            patView.getAddConditionBtnForTest().fire();
            assertTrue(patView.getConditionsListForTest().getItems().contains("FX Verified Condition"));

            patView.getNoteFieldForTest().setText("FX Verified Note");
            patView.getAddNoteBtnForTest().fire();
            assertTrue(patView.getNotesListForTest().getItems().contains("FX Verified Note"));

            // Prescription builder checks safety alerts with rule source & enforces ack checkbox
            DoctorPrescriptionsView rxView = new DoctorPrescriptionsView(ctx, rxCtrl, shell);
            Medicine paraCare = rxView.getCatalogTableForTest().getItems().stream()
                    .filter(m -> m.getName().contains("ParaCare")).findFirst().orElseThrow();
            Medicine feverEase = rxView.getCatalogTableForTest().getItems().stream()
                    .filter(m -> m.getName().contains("FeverEase")).findFirst().orElseThrow();

            rxView.getCatalogTableForTest().getSelectionModel().select(paraCare);
            rxView.getDosageFieldForTest().setText("500 mg");
            rxView.getFrequencyFieldForTest().setText("Twice daily");
            rxView.getDurationFieldForTest().setText("5");
            rxView.getAddDraftBtnForTest().fire();

            rxView.getCatalogTableForTest().getSelectionModel().select(feverEase);
            rxView.getDosageFieldForTest().setText("1 tab");
            rxView.getFrequencyFieldForTest().setText("Daily");
            rxView.getDurationFieldForTest().setText("3");
            rxView.getAddDraftBtnForTest().fire();

            assertEquals(2, rxView.getDraftTableForTest().getItems().size());
            assertFalse(rxView.getAlertsListForTest().getItems().isEmpty());
            assertTrue(rxView.getAckCheckBoxForTest().isVisible());

            // Saving without ack keeps draft intact; checking ack and saving clears draft
            rxView.getSaveBtnForTest().fire();
            assertEquals(2, rxView.getDraftTableForTest().getItems().size());

            rxView.getAckCheckBoxForTest().setSelected(true);
            rxView.getSaveBtnForTest().fire();
            assertTrue(rxView.getDraftTableForTest().getItems().isEmpty());

            // Switch theme to DARK and language to AR (RTL) on all views cleanly
            ctx.toggleTheme();
            ctx.toggleLanguage();
            assertEquals(ThemeMode.DARK, ctx.getThemeMode());
            assertEquals(Language.AR, ctx.getLanguage());
            assertEquals(NodeOrientation.RIGHT_TO_LEFT, ctx.getLanguage().getOrientation());
            dashView.applyThemeAndText();
            schedView.applyThemeAndText();
            apptView.applyThemeAndText();
            patView.applyThemeAndText();
            rxView.applyThemeAndText();
            shell.applyThemeAndText();
        });
    }
}
