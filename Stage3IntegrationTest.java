package com.pharmaguide360;

import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.gui.components.AppIcons;
import com.pharmaguide360.gui.components.HealthcareCards;
import com.pharmaguide360.gui.components.ImageAssetManager;
import com.pharmaguide360.gui.components.UiComponents.BadgeTone;
import com.pharmaguide360.gui.controllers.AdminCatalogController;
import com.pharmaguide360.gui.controllers.AdminDoctorsController;
import com.pharmaguide360.gui.controllers.AdminGovernanceController;
import com.pharmaguide360.gui.controllers.AdminPharmacyOperationsController;
import com.pharmaguide360.gui.controllers.AdminUsersController;
import com.pharmaguide360.gui.controllers.AuthController;
import com.pharmaguide360.gui.controllers.DashboardController;
import com.pharmaguide360.gui.controllers.DoctorAppointmentsController;
import com.pharmaguide360.gui.controllers.DoctorPatientsController;
import com.pharmaguide360.gui.controllers.DoctorPrescriptionsController;
import com.pharmaguide360.gui.controllers.DoctorScheduleController;
import com.pharmaguide360.gui.controllers.PatientAppointmentsController;
import com.pharmaguide360.gui.controllers.PatientMedicalHistoryController;
import com.pharmaguide360.gui.controllers.PatientMedicinesController;
import com.pharmaguide360.gui.controllers.PatientPharmacyController;
import com.pharmaguide360.gui.controllers.PatientPrescriptionsController;
import com.pharmaguide360.gui.navigation.NavigationManager;
import com.pharmaguide360.gui.theme.I18n;
import com.pharmaguide360.gui.theme.Language;
import com.pharmaguide360.gui.theme.ThemeMode;
import com.pharmaguide360.gui.theme.ThemePalette;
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
import com.pharmaguide360.gui.views.DoctorAppointmentsView;
import com.pharmaguide360.gui.views.DoctorDashboardView;
import com.pharmaguide360.gui.views.DoctorPatientsView;
import com.pharmaguide360.gui.views.DoctorPrescriptionsView;
import com.pharmaguide360.gui.views.DoctorScheduleView;
import com.pharmaguide360.gui.views.LoginView;
import com.pharmaguide360.gui.views.MainShellView;
import com.pharmaguide360.gui.views.PatientAppointmentsView;
import com.pharmaguide360.gui.views.PatientDashboardView;
import com.pharmaguide360.gui.views.PatientMedicalHistoryView;
import com.pharmaguide360.gui.views.PatientMedicinesView;
import com.pharmaguide360.gui.views.PatientPharmacyView;
import com.pharmaguide360.gui.views.PatientPrescriptionsView;
import com.pharmaguide360.gui.views.ProfileView;
import com.pharmaguide360.storage.TestDatasetPopulator;
import java.nio.file.Path;
import java.util.List;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/**
 * End-to-end Stage 3 integration tests verifying reusable HealthcareCards, bilingual I18n parity,
 * Light/Dark and EN/AR switching, and backend data binding across every screen for all 3 roles.
 */
class Stage3IntegrationTest {

    @TempDir
    Path tempDir;

    @BeforeAll
    static void initFx() {
        FxTestHelper.ensureToolkit();
    }

    @Test
    void i18nHasCompleteEnglishAndArabicParity() {
        assertEquals(I18n.getEnglishKeys().keySet(), I18n.getArabicKeys().keySet(),
                "English and Arabic localization keys must match 1:1");
        assertTrue(I18n.hasKey("hero.patient.badge"));
        assertTrue(I18n.hasKey("hero.doctor.badge"));
        assertTrue(I18n.hasKey("hero.admin.badge"));
        assertTrue(I18n.hasKey("card.doctor.fee"));
    }

    @Test
    void healthcareCardsRenderRealBackendDataWithoutFabricatedRatings() throws Exception {
        Path testDb = tempDir.resolve("cards-test.dat");
        AppContext ctx = AppContext.initializeTestEnvironment(testDb);
        new AuthController(ctx).login(TestDatasetPopulator.TEST_PATIENT1_EMAIL, TestDatasetPopulator.TEST_PASSWORD);

        var docs = ctx.getAppointmentService().searchDoctors("");
        var pharms = ctx.getPharmacyService().getAllPharmacies();
        var meds = ctx.getMedicineService().getAllMedicines();

        assertFalse(docs.isEmpty());
        assertFalse(pharms.isEmpty());
        assertFalse(meds.isEmpty());

        FxTestHelper.runOnFxThread(() -> {
            ThemePalette light = ThemePalette.of(ThemeMode.LIGHT);
            ThemePalette dark = ThemePalette.of(ThemeMode.DARK);

            VBox docCard = HealthcareCards.doctorCard(docs.get(0), Language.EN, light, () -> {});
            String docText = collectAllLabels(docCard);
            assertTrue(docText.contains(docs.get(0).getName()));
            assertTrue(docText.contains(docs.get(0).getSpecialization()));
            assertFalse(docText.toLowerCase().contains("rating"));
            assertFalse(docText.contains("★"));

            VBox pharmCard = HealthcareCards.pharmacyCard(pharms.get(0), Language.AR, dark, () -> {});
            String pharmText = collectAllLabels(pharmCard);
            assertTrue(pharmText.contains(pharms.get(0).getName()));
            assertTrue(pharmText.contains(pharms.get(0).getAddress()));

            VBox medCard = HealthcareCards.medicineCard(meds.get(0), "Available", Language.EN, light, () -> {});
            assertTrue(collectAllLabels(medCard).contains(meds.get(0).getName()));

            VBox hospitalCard = HealthcareCards.hospitalNetworkCard(docs, null, "Cardiology", Language.EN, light);
            assertTrue(collectAllLabels(hospitalCard).contains(String.valueOf(
                    docs.stream().filter(d -> d.isActive()).count())));

            VBox hero = HealthcareCards.heroBanner("Hero Title", "Sub", "Badge",
                    ImageAssetManager.ILL_PATIENT_CARE, List.of(), dark);
            assertTrue(collectAllLabels(hero).contains("Hero Title"));

            VBox empty = HealthcareCards.illustratedEmptyState(ImageAssetManager.ILL_APPOINTMENTS,
                    "Empty", "Nothing here", light);
            assertTrue(collectAllLabels(empty).contains("Empty"));

            VBox banner = HealthcareCards.sectionBanner("Sec", "Desc", AppIcons.IconType.CALENDAR,
                    ImageAssetManager.ILL_APPOINTMENTS, "Patient Portal", BadgeTone.TEAL, light);
            assertTrue(collectAllLabels(banner).contains("Sec"));
        });
    }

    @Test
    void allPatientDoctorAndAdminScreensRenderCleanlyWithRealDataAcrossThemesAndLanguages() throws Exception {
        Path testDb = tempDir.resolve("screens-test.dat");
        AppContext ctx = AppContext.initializeTestEnvironment(testDb);

        AuthController auth = new AuthController(ctx);
        DashboardController dashCtrl = new DashboardController(ctx);
        NavigationManager nav = new NavigationManager(ctx);

        // 1. Login screen + Patient screens (7 screens + Profile)
        FxTestHelper.runOnFxThread(() -> {
            LoginView login = new LoginView(ctx, nav, auth);
            login.applyThemeAndText();
            assertNotNull(login.getSignInButton());
        });

        auth.login(TestDatasetPopulator.TEST_PATIENT1_EMAIL, TestDatasetPopulator.TEST_PASSWORD);
        FxTestHelper.runOnFxThread(() -> {
            MainShellView shell = new MainShellView(ctx, nav);
            PatientDashboardView patDash = new PatientDashboardView(ctx, dashCtrl, shell, nav);
            PatientAppointmentsView patAppts = new PatientAppointmentsView(ctx, new PatientAppointmentsController(ctx), shell);
            PatientMedicinesView patMeds = new PatientMedicinesView(ctx, new PatientMedicinesController(ctx), shell);
            PatientMedicalHistoryView patHist = new PatientMedicalHistoryView(ctx, new PatientMedicalHistoryController(ctx));
            PatientPrescriptionsView patRx = new PatientPrescriptionsView(ctx, new PatientPrescriptionsController(ctx), shell);
            PatientPharmacyView patPharm = new PatientPharmacyView(ctx, new PatientPharmacyController(ctx), shell);
            ProfileView patProf = new ProfileView(ctx, dashCtrl, shell);

            assertFalse(patDash.getAppointmentsTableForTest().getItems().isEmpty());
            assertFalse(patMeds.getCatalogCardsPaneForTest().getChildren().isEmpty());
            assertFalse(patPharm.getPharmaciesTable().getItems().isEmpty());

            ctx.toggleTheme();
            ctx.toggleLanguage();
            patDash.applyThemeAndText();
            patAppts.applyThemeAndText();
            patMeds.applyThemeAndText();
            patHist.applyThemeAndText();
            patRx.applyThemeAndText();
            patPharm.applyThemeAndText();
            patProf.applyThemeAndText();
            assertTrue(I18n.get(Language.AR, "hero.patient.badge").length() > 0);

            ctx.toggleTheme();
            ctx.toggleLanguage();
        });
        ctx.getUserService().logout();

        // 2. Doctor screens (5 screens + Profile)
        auth.login(TestDatasetPopulator.TEST_DOCTOR1_EMAIL, TestDatasetPopulator.TEST_PASSWORD);
        FxTestHelper.runOnFxThread(() -> {
            MainShellView shell = new MainShellView(ctx, nav);
            DoctorDashboardView docDash = new DoctorDashboardView(ctx, dashCtrl, shell, nav);
            DoctorScheduleView docSched = new DoctorScheduleView(ctx, new DoctorScheduleController(ctx), shell);
            DoctorAppointmentsView docAppts = new DoctorAppointmentsView(ctx, new DoctorAppointmentsController(ctx), shell);
            DoctorPatientsView docPatients = new DoctorPatientsView(ctx, new DoctorPatientsController(ctx), shell);
            DoctorPrescriptionsView docRx = new DoctorPrescriptionsView(ctx, new DoctorPrescriptionsController(ctx), shell);
            ProfileView docProf = new ProfileView(ctx, dashCtrl, shell);

            assertFalse(docDash.getApptsTableForTest().getItems().isEmpty());
            assertFalse(docSched.getPeriodsTableForTest().getItems().isEmpty());
            assertFalse(docPatients.getPatientsListForTest().getItems().isEmpty());

            ctx.toggleTheme();
            ctx.toggleLanguage();
            docDash.applyThemeAndText();
            docSched.applyThemeAndText();
            docAppts.applyThemeAndText();
            docPatients.applyThemeAndText();
            docRx.applyThemeAndText();
            docProf.applyThemeAndText();
            ctx.toggleTheme();
            ctx.toggleLanguage();
        });
        ctx.getUserService().logout();

        // 3. Admin screens (11 screens + Profile)
        auth.login(TestDatasetPopulator.TEST_ADMIN_EMAIL, TestDatasetPopulator.TEST_PASSWORD);
        FxTestHelper.runOnFxThread(() -> {
            MainShellView shell = new MainShellView(ctx, nav);
            AdminUsersController usersCtrl = new AdminUsersController(ctx);
            AdminDoctorsController docsCtrl = new AdminDoctorsController(ctx);
            AdminCatalogController catCtrl = new AdminCatalogController(ctx);
            AdminPharmacyOperationsController opsCtrl = new AdminPharmacyOperationsController(ctx);
            AdminGovernanceController govCtrl = new AdminGovernanceController(ctx);

            AdminDashboardView admDash = new AdminDashboardView(ctx, dashCtrl, shell, nav);
            AdminUsersView admUsers = new AdminUsersView(ctx, usersCtrl, shell);
            AdminDoctorsView admDocs = new AdminDoctorsView(ctx, docsCtrl, shell);
            AdminPharmaciesView admPharms = new AdminPharmaciesView(ctx, opsCtrl, shell);
            AdminInventoryView admInv = new AdminInventoryView(ctx, opsCtrl, shell);
            AdminOrdersView admOrders = new AdminOrdersView(ctx, opsCtrl, shell);
            AdminMedicinesView admMeds = new AdminMedicinesView(ctx, catCtrl, shell);
            AdminSafetyRulesView admRules = new AdminSafetyRulesView(ctx, catCtrl, shell);
            AdminReportsView admReports = new AdminReportsView(ctx, govCtrl);
            AdminAuditView admAudit = new AdminAuditView(ctx, govCtrl);
            AdminBackupHealthView admHealth = new AdminBackupHealthView(ctx, govCtrl, shell);
            ProfileView admProf = new ProfileView(ctx, dashCtrl, shell);

            assertFalse(admUsers.getUsersTableForTest().getItems().isEmpty());
            assertFalse(admDocs.getDoctorsTableForTest().getItems().isEmpty());
            assertFalse(admPharms.getPharmaciesTableForTest().getItems().isEmpty());
            assertFalse(admMeds.getMedicinesTableForTest().getItems().isEmpty());
            assertFalse(admOrders.getOrdersTableForTest().getItems().isEmpty());
            assertFalse(admRules.getRulesTableForTest().getItems().isEmpty());

            ctx.toggleTheme();
            ctx.toggleLanguage();
            admDash.applyThemeAndText();
            admUsers.applyThemeAndText();
            admDocs.applyThemeAndText();
            admPharms.applyThemeAndText();
            admInv.applyThemeAndText();
            admOrders.applyThemeAndText();
            admMeds.applyThemeAndText();
            admRules.applyThemeAndText();
            admReports.applyThemeAndText();
            admAudit.applyThemeAndText();
            admHealth.applyThemeAndText();
            admProf.applyThemeAndText();
        });
    }

    private static String collectAllLabels(Node node) {
        StringBuilder sb = new StringBuilder();
        collectLabelsRecursive(node, sb);
        return sb.toString();
    }

    private static void collectLabelsRecursive(Node node, StringBuilder sb) {
        if (node instanceof Label label && label.getText() != null) {
            sb.append(label.getText()).append('\n');
        } else if (node instanceof javafx.scene.control.Button btn && btn.getText() != null) {
            sb.append(btn.getText()).append('\n');
        }
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                collectLabelsRecursive(child, sb);
            }
        }
    }
}
