package com.pharmaguide360;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pharmaguide360.appointments.AppointmentStatus;
import com.pharmaguide360.exceptions.UnauthorizedException;
import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.gui.components.PasswordFieldWithToggle;
import com.pharmaguide360.gui.controllers.AuthController;
import com.pharmaguide360.gui.controllers.DashboardController;
import com.pharmaguide360.gui.controllers.DashboardController.AdminDashboardData;
import com.pharmaguide360.gui.controllers.DashboardController.DoctorDashboardData;
import com.pharmaguide360.gui.controllers.DashboardController.PatientDashboardData;
import com.pharmaguide360.gui.navigation.NavigationManager;
import com.pharmaguide360.gui.navigation.ScreenId;
import com.pharmaguide360.gui.theme.I18n;
import com.pharmaguide360.gui.theme.Language;
import com.pharmaguide360.gui.theme.ThemeMode;
import com.pharmaguide360.gui.views.AdminDashboardView;
import com.pharmaguide360.gui.views.DoctorDashboardView;
import com.pharmaguide360.gui.views.ForgotPasswordView;
import com.pharmaguide360.gui.views.LoginView;
import com.pharmaguide360.gui.views.MainShellView;
import com.pharmaguide360.gui.views.PatientDashboardView;
import com.pharmaguide360.gui.views.ProfileView;
import com.pharmaguide360.gui.views.RegisterView;
import com.pharmaguide360.storage.DataStorage;
import com.pharmaguide360.storage.Database;
import com.pharmaguide360.storage.SampleData;
import java.nio.file.Path;
import javafx.geometry.NodeOrientation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GuiFoundationTest {
    @TempDir
    Path tempDir;

    private AppContext context;
    private NavigationManager navigator;
    private AuthController authController;
    private DashboardController dashboardController;

    @BeforeEach
    void setUp() {
        Database db = new Database();
        SampleData.populate(db);
        DataStorage storage = new DataStorage(tempDir.resolve("gui-test.dat"));
        context = new AppContext(storage, db);
        navigator = new NavigationManager(context);
        authController = new AuthController(context);
        dashboardController = new DashboardController(context);
    }

    @Test
    void roleBasedNavigationBlocksUnauthorizedScreens() {
        assertThrows(UnauthorizedException.class, () -> navigator.navigateTo(ScreenId.PATIENT_DASHBOARD));
        assertThrows(UnauthorizedException.class, () -> navigator.navigateTo(ScreenId.DOCTOR_DASHBOARD));
        assertThrows(UnauthorizedException.class, () -> navigator.navigateTo(ScreenId.ADMIN_DASHBOARD));
        assertThrows(UnauthorizedException.class, () -> navigator.navigateTo(ScreenId.PROFILE));

        authController.login(SampleData.PATIENT_EMAIL, SampleData.PATIENT_PASSWORD);
        navigator.navigateToDashboardForCurrentUser();
        assertEquals(ScreenId.PATIENT_DASHBOARD, navigator.getCurrentScreen());
        assertThrows(UnauthorizedException.class, () -> navigator.navigateTo(ScreenId.DOCTOR_DASHBOARD));
        assertThrows(UnauthorizedException.class, () -> navigator.navigateTo(ScreenId.ADMIN_DASHBOARD));
        navigator.navigateTo(ScreenId.PROFILE);
        assertEquals(ScreenId.PROFILE, navigator.getCurrentScreen());

        navigator.logout();
        assertEquals(ScreenId.LOGIN, navigator.getCurrentScreen());
        assertThrows(UnauthorizedException.class, () -> navigator.navigateTo(ScreenId.PATIENT_DASHBOARD));
    }

    @Test
    void dashboardsLoadRealServiceDataAndEnforceServiceLayerSecurity() {
        authController.login(SampleData.PATIENT_EMAIL, SampleData.PATIENT_PASSWORD);
        PatientDashboardData patientData = dashboardController.loadPatientDashboard();
        assertEquals(1, patientData.appointments().size());
        assertThrows(UnauthorizedException.class, () -> dashboardController.loadDoctorDashboard());
        assertThrows(UnauthorizedException.class, () -> dashboardController.loadAdminDashboard(""));
        navigator.logout();

        authController.login(SampleData.DOCTOR_EMAIL, SampleData.DOCTOR_PASSWORD);
        DoctorDashboardData doctorData = dashboardController.loadDoctorDashboard();
        assertEquals(1, doctorData.appointments().size());
        assertEquals(1, doctorData.pendingCount());
        int apptId = doctorData.appointments().get(0).getAppointmentId();
        dashboardController.confirmAppointment(apptId);
        assertEquals(AppointmentStatus.CONFIRMED,
                dashboardController.loadDoctorDashboard().appointments().get(0).getStatus());
        assertThrows(UnauthorizedException.class, () -> dashboardController.loadPatientDashboard());
        navigator.logout();

        authController.login(SampleData.ADMIN_EMAIL, SampleData.ADMIN_PASSWORD);
        AdminDashboardData adminData = dashboardController.loadAdminDashboard("");
        assertEquals(5, adminData.users().size());
        assertEquals(9, adminData.medicineCount());
        assertEquals(2, adminData.pharmacyCount());
        assertFalse(adminData.lowStockRows().isEmpty());
    }

    @Test
    void registrationAndForgotPasswordPersistRealAccounts() {
        authController.registerPatient("Nadia Test", "nadia@test.com", "Nadia1234",
                "+10000000111", java.time.LocalDate.of(1994, 4, 15), "Female", "99 Demo St");
        authController.resetForgottenPassword("nadia@test.com", "+10000000111", "Nadia5678", "Nadia5678");
        assertNotNull(authController.login("nadia@test.com", "Nadia5678"));
    }

    @Test
    void localizationAndThemeModesCoverAllKeysAndOrientations() {
        assertEquals(I18n.getEnglishKeys().keySet(), I18n.getArabicKeys().keySet());
        assertEquals(NodeOrientation.LEFT_TO_RIGHT, Language.EN.getOrientation());
        assertEquals(NodeOrientation.RIGHT_TO_LEFT, Language.AR.getOrientation());
        assertEquals(ThemeMode.LIGHT, context.getThemeMode());
        context.toggleTheme();
        assertEquals(ThemeMode.DARK, context.getThemeMode());
        context.toggleLanguage();
        assertEquals(Language.AR, context.getLanguage());
    }

    @Test
    void javafxViewsConstructAndToggleVisibilityAndThemesCleanly() throws Exception {
        FxTestHelper.runOnFxThread(() -> {
            PasswordFieldWithToggle pw = new PasswordFieldWithToggle("Password",
                    context.getPalette(), context.getLanguage());
            pw.getPasswordField().setText("Secret123");
            assertFalse(pw.isRevealed());
            pw.getToggleButton().fire();
            assertTrue(pw.isRevealed());
            assertEquals("Secret123", pw.getVisibleField().getText());

            LoginView loginView = new LoginView(context, navigator, authController);
            RegisterView registerView = new RegisterView(context, navigator, authController);
            ForgotPasswordView forgotView = new ForgotPasswordView(context, navigator, authController);
            MainShellView shell = new MainShellView(context, navigator);

            context.toggleTheme();
            context.toggleLanguage();
            loginView.applyThemeAndText();
            registerView.applyThemeAndText();
            forgotView.applyThemeAndText();

            authController.login(SampleData.PATIENT_EMAIL, SampleData.PATIENT_PASSWORD);
            PatientDashboardView patientView = new PatientDashboardView(context, dashboardController, shell);
            ProfileView profileView = new ProfileView(context, dashboardController, shell);
            shell.setContent(ScreenId.PATIENT_DASHBOARD, patientView);
            assertNotNull(profileView);
            navigator.logout();

            authController.login(SampleData.DOCTOR_EMAIL, SampleData.DOCTOR_PASSWORD);
            DoctorDashboardView doctorView = new DoctorDashboardView(context, dashboardController, shell);
            shell.setContent(ScreenId.DOCTOR_DASHBOARD, doctorView);
            navigator.logout();

            authController.login(SampleData.ADMIN_EMAIL, SampleData.ADMIN_PASSWORD);
            AdminDashboardView adminView = new AdminDashboardView(context, dashboardController, shell);
            shell.setContent(ScreenId.ADMIN_DASHBOARD, adminView);
            navigator.logout();
        });
    }
}
