package com.pharmaguide360.gui;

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
import com.pharmaguide360.gui.navigation.ScreenId;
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
import com.pharmaguide360.gui.views.ForgotPasswordView;
import com.pharmaguide360.gui.views.LoginView;
import com.pharmaguide360.gui.views.MainShellView;
import com.pharmaguide360.gui.views.PatientAppointmentsView;
import com.pharmaguide360.gui.views.PatientDashboardView;
import com.pharmaguide360.gui.views.PatientMedicalHistoryView;
import com.pharmaguide360.gui.views.PatientMedicinesView;
import com.pharmaguide360.gui.views.PatientPharmacyView;
import com.pharmaguide360.gui.views.PatientPrescriptionsView;
import com.pharmaguide360.gui.views.ProfileView;
import com.pharmaguide360.gui.views.RegisterView;
import com.pharmaguide360.storage.TestDatasetPopulator;
import java.nio.file.Path;
import java.nio.file.Paths;
import javafx.application.Application;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

/**
 * Primary JavaFX desktop application entry point (pure Java UI, no FXML, no CSS).
 */
public class PharmaGuideApp extends Application {
    static {
        GuiLauncher.ensureWritableJavaFxCache();
    }

    private static final String DEFAULT_DATA_FILE = "data/pharmaguide360.dat";

    private AppContext context;
    private NavigationManager navigator;
    private AuthController authController;
    private DashboardController dashboardController;
    private PatientAppointmentsController appointmentsController;
    private PatientMedicinesController medicinesController;
    private PatientMedicalHistoryController medicalHistoryController;
    private PatientPrescriptionsController prescriptionsController;
    private PatientPharmacyController pharmacyController;
    private DoctorScheduleController doctorScheduleController;
    private DoctorAppointmentsController doctorAppointmentsController;
    private DoctorPatientsController doctorPatientsController;
    private DoctorPrescriptionsController doctorPrescriptionsController;
    private AdminUsersController adminUsersController;
    private AdminDoctorsController adminDoctorsController;
    private AdminPharmacyOperationsController adminPharmacyOpsController;
    private AdminCatalogController adminCatalogController;
    private AdminGovernanceController adminGovernanceController;

    private Scene scene;
    private LoginView loginView;
    private RegisterView registerView;
    private ForgotPasswordView forgotPasswordView;
    private MainShellView shellView;
    private Parent activeAuthenticatedContent;

    @Override
    public void start(Stage stage) {
        var unnamed = getParameters().getUnnamed();
        boolean resetTestEnv = unnamed.stream().anyMatch(arg -> "--reset-test-data".equalsIgnoreCase(arg));
        boolean useTestEnv = resetTestEnv || unnamed.stream().anyMatch(arg -> "--test".equalsIgnoreCase(arg));
        if (resetTestEnv) {
            try {
                this.context = AppContext.resetTestEnvironment();
            } catch (java.io.IOException e) {
                throw new IllegalStateException("Failed to reset isolated test environment: " + e.getMessage(), e);
            }
        } else if (useTestEnv) {
            this.context = AppContext.initializeTestEnvironment(Paths.get(TestDatasetPopulator.TEST_DATA_FILE));
        } else {
            String dataPath = unnamed.stream()
                    .filter(arg -> !arg.startsWith("--"))
                    .findFirst()
                    .orElse(DEFAULT_DATA_FILE);
            this.context = AppContext.initialize(Paths.get(dataPath));
        }
        this.navigator = new NavigationManager(context);
        this.authController = new AuthController(context);
        this.dashboardController = new DashboardController(context);
        this.appointmentsController = new PatientAppointmentsController(context);
        this.medicinesController = new PatientMedicinesController(context);
        this.medicalHistoryController = new PatientMedicalHistoryController(context);
        this.prescriptionsController = new PatientPrescriptionsController(context);
        this.pharmacyController = new PatientPharmacyController(context);
        this.doctorScheduleController = new DoctorScheduleController(context);
        this.doctorAppointmentsController = new DoctorAppointmentsController(context);
        this.doctorPatientsController = new DoctorPatientsController(context);
        this.doctorPrescriptionsController = new DoctorPrescriptionsController(context);
        this.adminUsersController = new AdminUsersController(context);
        this.adminDoctorsController = new AdminDoctorsController(context);
        this.adminPharmacyOpsController = new AdminPharmacyOperationsController(context);
        this.adminCatalogController = new AdminCatalogController(context);
        this.adminGovernanceController = new AdminGovernanceController(context);

        this.loginView = new LoginView(context, navigator, authController);
        this.registerView = new RegisterView(context, navigator, authController);
        this.forgotPasswordView = new ForgotPasswordView(context, navigator, authController);
        this.shellView = new MainShellView(context, navigator);

        this.scene = new Scene(loginView, 1140, 740);
        this.scene.setNodeOrientation(context.getLanguage().getOrientation());

        navigator.setOnNavigate(this::renderScreen);
        context.themeModeProperty().addListener((obs, o, n) -> applyThemeAndLanguage());
        context.languageProperty().addListener((obs, o, n) -> applyThemeAndLanguage());

        stage.setTitle(context.tr("app.title"));
        stage.setMinWidth(960);
        stage.setMinHeight(640);
        stage.setScene(scene);
        stage.setOnCloseRequest(e -> context.saveQuietly());
        stage.show();
    }

    private void renderScreen(ScreenId screenId) {
        switch (screenId) {
            case LOGIN -> {
                activeAuthenticatedContent = null;
                if (pharmacyController != null) {
                    pharmacyController.clearCart();
                }
                loginView.resetOnNavigate();
                scene.setRoot(loginView);
            }
            case REGISTER -> scene.setRoot(registerView);
            case FORGOT_PASSWORD -> scene.setRoot(forgotPasswordView);
            case PATIENT_DASHBOARD -> showInShell(screenId,
                    new PatientDashboardView(context, dashboardController, shellView, navigator));
            case PATIENT_APPOINTMENTS -> showInShell(screenId,
                    new PatientAppointmentsView(context, appointmentsController, shellView));
            case PATIENT_MEDICINES -> showInShell(screenId,
                    new PatientMedicinesView(context, medicinesController, shellView));
            case PATIENT_MEDICAL_HISTORY -> showInShell(screenId,
                    new PatientMedicalHistoryView(context, medicalHistoryController));
            case PATIENT_PRESCRIPTIONS -> showInShell(screenId,
                    new PatientPrescriptionsView(context, prescriptionsController, shellView));
            case PATIENT_PHARMACY -> showInShell(screenId,
                    new PatientPharmacyView(context, pharmacyController, shellView));
            case DOCTOR_DASHBOARD -> showInShell(screenId,
                    new DoctorDashboardView(context, dashboardController, shellView, navigator));
            case DOCTOR_SCHEDULE -> showInShell(screenId,
                    new DoctorScheduleView(context, doctorScheduleController, shellView));
            case DOCTOR_APPOINTMENTS -> showInShell(screenId,
                    new DoctorAppointmentsView(context, doctorAppointmentsController, shellView));
            case DOCTOR_PATIENTS -> showInShell(screenId,
                    new DoctorPatientsView(context, doctorPatientsController, shellView));
            case DOCTOR_PRESCRIPTIONS -> showInShell(screenId,
                    new DoctorPrescriptionsView(context, doctorPrescriptionsController, shellView));
            case ADMIN_DASHBOARD -> showInShell(screenId,
                    new AdminDashboardView(context, dashboardController, shellView, navigator));
            case ADMIN_USERS -> showInShell(screenId,
                    new AdminUsersView(context, adminUsersController, shellView));
            case ADMIN_DOCTORS -> showInShell(screenId,
                    new AdminDoctorsView(context, adminDoctorsController, shellView));
            case ADMIN_PHARMACIES -> showInShell(screenId,
                    new AdminPharmaciesView(context, adminPharmacyOpsController, shellView));
            case ADMIN_MEDICINES -> showInShell(screenId,
                    new AdminMedicinesView(context, adminCatalogController, shellView));
            case ADMIN_INVENTORY -> showInShell(screenId,
                    new AdminInventoryView(context, adminPharmacyOpsController, shellView));
            case ADMIN_ORDERS -> showInShell(screenId,
                    new AdminOrdersView(context, adminPharmacyOpsController, shellView));
            case ADMIN_RULES -> showInShell(screenId,
                    new AdminSafetyRulesView(context, adminCatalogController, shellView));
            case ADMIN_REPORTS -> showInShell(screenId,
                    new AdminReportsView(context, adminGovernanceController));
            case ADMIN_AUDIT -> showInShell(screenId,
                    new AdminAuditView(context, adminGovernanceController));
            case ADMIN_SYSTEM -> showInShell(screenId,
                    new AdminBackupHealthView(context, adminGovernanceController, shellView));
            case PROFILE -> showInShell(screenId,
                    new ProfileView(context, dashboardController, shellView));
        }
        applyThemeAndLanguage();
    }

    private void showInShell(ScreenId screenId, Parent content) {
        this.activeAuthenticatedContent = content;
        shellView.clearNotification();
        shellView.setContent(screenId, content);
        scene.setRoot(shellView);
    }

    private void applyThemeAndLanguage() {
        if (scene != null) {
            scene.setNodeOrientation(context.getLanguage().getOrientation());
        }
        loginView.applyThemeAndText();
        registerView.applyThemeAndText();
        forgotPasswordView.applyThemeAndText();
        shellView.applyThemeAndText();
        if (activeAuthenticatedContent instanceof PatientDashboardView v) {
            v.applyThemeAndText();
        } else if (activeAuthenticatedContent instanceof PatientAppointmentsView v) {
            v.applyThemeAndText();
        } else if (activeAuthenticatedContent instanceof PatientMedicinesView v) {
            v.applyThemeAndText();
        } else if (activeAuthenticatedContent instanceof PatientMedicalHistoryView v) {
            v.applyThemeAndText();
        } else if (activeAuthenticatedContent instanceof PatientPrescriptionsView v) {
            v.applyThemeAndText();
        } else if (activeAuthenticatedContent instanceof PatientPharmacyView v) {
            v.applyThemeAndText();
        } else if (activeAuthenticatedContent instanceof DoctorDashboardView v) {
            v.applyThemeAndText();
        } else if (activeAuthenticatedContent instanceof DoctorScheduleView v) {
            v.applyThemeAndText();
        } else if (activeAuthenticatedContent instanceof DoctorAppointmentsView v) {
            v.applyThemeAndText();
        } else if (activeAuthenticatedContent instanceof DoctorPatientsView v) {
            v.applyThemeAndText();
        } else if (activeAuthenticatedContent instanceof DoctorPrescriptionsView v) {
            v.applyThemeAndText();
        } else if (activeAuthenticatedContent instanceof AdminDashboardView v) {
            v.applyThemeAndText();
        } else if (activeAuthenticatedContent instanceof AdminUsersView v) {
            v.applyThemeAndText();
        } else if (activeAuthenticatedContent instanceof AdminDoctorsView v) {
            v.applyThemeAndText();
        } else if (activeAuthenticatedContent instanceof AdminPharmaciesView v) {
            v.applyThemeAndText();
        } else if (activeAuthenticatedContent instanceof AdminMedicinesView v) {
            v.applyThemeAndText();
        } else if (activeAuthenticatedContent instanceof AdminInventoryView v) {
            v.applyThemeAndText();
        } else if (activeAuthenticatedContent instanceof AdminOrdersView v) {
            v.applyThemeAndText();
        } else if (activeAuthenticatedContent instanceof AdminSafetyRulesView v) {
            v.applyThemeAndText();
        } else if (activeAuthenticatedContent instanceof AdminReportsView v) {
            v.applyThemeAndText();
        } else if (activeAuthenticatedContent instanceof AdminAuditView v) {
            v.applyThemeAndText();
        } else if (activeAuthenticatedContent instanceof AdminBackupHealthView v) {
            v.applyThemeAndText();
        } else if (activeAuthenticatedContent instanceof ProfileView v) {
            v.applyThemeAndText();
        }
    }

    @Override
    public void stop() {
        if (context != null) {
            context.getUserService().logout();
            context.saveQuietly();
        }
    }
}
