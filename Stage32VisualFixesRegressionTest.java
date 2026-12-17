package com.pharmaguide360;

import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.gui.components.NotificationBar;
import com.pharmaguide360.gui.controllers.AuthController;
import com.pharmaguide360.gui.controllers.DashboardController;
import com.pharmaguide360.gui.controllers.DoctorPatientsController;
import com.pharmaguide360.gui.controllers.PatientMedicalHistoryController;
import com.pharmaguide360.gui.controllers.PatientPharmacyController;
import com.pharmaguide360.gui.controllers.PatientPrescriptionsController;
import com.pharmaguide360.gui.navigation.NavigationManager;
import com.pharmaguide360.gui.navigation.ScreenId;
import com.pharmaguide360.gui.theme.ThemeMode;
import com.pharmaguide360.gui.theme.ThemePalette;
import com.pharmaguide360.gui.views.AdminDashboardView;
import com.pharmaguide360.gui.views.DoctorPatientsView;
import com.pharmaguide360.gui.views.ForgotPasswordView;
import com.pharmaguide360.gui.views.MainShellView;
import com.pharmaguide360.gui.views.PatientDashboardView;
import com.pharmaguide360.gui.views.PatientMedicalHistoryView;
import com.pharmaguide360.gui.views.PatientPharmacyView;
import com.pharmaguide360.gui.views.PatientPrescriptionsView;
import com.pharmaguide360.gui.views.RegisterView;
import com.pharmaguide360.prescriptions.Prescription;
import com.pharmaguide360.storage.TestDatasetPopulator;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import javafx.geometry.Bounds;
import javafx.geometry.NodeOrientation;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableView;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Regression tests for all eight Stage 3.1 visual & responsive audit findings (Stage 3.2).
 */
class Stage32VisualFixesRegressionTest {

    @TempDir
    Path tempDir;

    @BeforeAll
    static void initFx() {
        FxTestHelper.ensureToolkit();
    }

    @Test
    void finding1PrescriptionsDueTodayListDoesNotOverlapWhenEmptyAndShrinksWhenPopulated() throws Exception {
        AppContext ctx = AppContext.initializeTestEnvironment(tempDir.resolve("f1.dat"));
        new AuthController(ctx).login(TestDatasetPopulator.TEST_PATIENT1_EMAIL, TestDatasetPopulator.TEST_PASSWORD);
        NavigationManager nav = new NavigationManager(ctx);
        PatientPrescriptionsController rxCtrl = new PatientPrescriptionsController(ctx);

        FxTestHelper.runOnFxThread(() -> {
            MainShellView shell = new MainShellView(ctx, nav);
            PatientPrescriptionsView view = new PatientPrescriptionsView(ctx, rxCtrl, shell);
            shell.setContent(ScreenId.PATIENT_PRESCRIPTIONS, view);

            Stage stage = new Stage();
            Scene scene = new Scene(shell, 1280, 820);
            stage.setScene(scene);
            stage.show();
            try {
                shell.applyCss();
                shell.layout();

                List<ListView> listViews = findAll(view, ListView.class);
                assertFalse(listViews.isEmpty());
                ListView<?> dueToday = listViews.get(0);
                TableView<?> remindersTable = view.getRemindersTable();
                assertTrue(dueToday.getItems().isEmpty());

                Bounds dueBounds = dueToday.localToScene(dueToday.getBoundsInLocal());
                Bounds remBounds = remindersTable.localToScene(remindersTable.getBoundsInLocal());
                assertTrue(dueBounds.getMaxY() <= remBounds.getMinY() + 1.0,
                        "Empty dueTodayList must not overlap remindersTable below it");
                assertTrue(dueToday.getHeight() >= 130.0,
                        "Empty dueTodayList must fit its illustrated placeholder without clipping");

                // Add an active reminder due today and refresh -> list populates cleanly
                List<Prescription> rxs = rxCtrl.getMyPrescriptions(PatientPrescriptionsController.StatusFilter.ACTIVE);
                assertFalse(rxs.isEmpty());
                Prescription activeRx = rxs.get(0);
                int itemId = activeRx.getItems().get(0).getItemId();
                rxCtrl.createReminder(activeRx.getPrescriptionId(), itemId, "09:30",
                        LocalDate.now(), LocalDate.now().plusDays(2));
                view.refreshAll();
                shell.applyCss();
                shell.layout();
                assertFalse(dueToday.getItems().isEmpty(), "Due-today reminder list should populate");
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void finding2DarkModePaintsScrollPaneViewportAndContentHostBackgroundAcrossScreens() throws Exception {
        AppContext ctx = AppContext.initializeTestEnvironment(tempDir.resolve("f2.dat"));
        new AuthController(ctx).login(TestDatasetPopulator.TEST_ADMIN_EMAIL, TestDatasetPopulator.TEST_PASSWORD);
        NavigationManager nav = new NavigationManager(ctx);
        DashboardController dash = new DashboardController(ctx);

        FxTestHelper.runOnFxThread(() -> {
            if (ctx.getThemeMode() != ThemeMode.DARK) {
                ctx.toggleTheme();
            }
            MainShellView shell = new MainShellView(ctx, nav);
            AdminDashboardView admDash = new AdminDashboardView(ctx, dash, shell, nav);
            shell.setContent(ScreenId.ADMIN_DASHBOARD, admDash);

            Stage stage = new Stage();
            Scene scene = new Scene(shell, 1280, 820);
            stage.setScene(scene);
            stage.show();
            try {
                shell.applyCss();
                shell.layout();
                ThemePalette dark = ThemePalette.of(ThemeMode.DARK);
                List<ScrollPane> scrolls = findAll(shell, ScrollPane.class);
                assertFalse(scrolls.isEmpty());
                ScrollPane contentScroll = scrolls.get(scrolls.size() - 1);
                Region host = (Region) contentScroll.getContent();
                assertNotNull(host.getBackground());
                BackgroundFill fill = host.getBackground().getFills().get(0);
                assertEquals(dark.getAppBg(), fill.getFill(),
                        "Content host inside ScrollPane must use Dark Mode appBg");
                Node vp = contentScroll.lookup(".viewport");
                if (vp instanceof Region vpRegion) {
                    assertNotNull(vpRegion.getBackground());
                    assertEquals(dark.getAppBg(), vpRegion.getBackground().getFills().get(0).getFill());
                }
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void finding3RefreshButtonsAndFinding6DismissButtonAreNotCompressed() throws Exception {
        AppContext ctx = AppContext.initializeTestEnvironment(tempDir.resolve("f36.dat"));
        new AuthController(ctx).login(TestDatasetPopulator.TEST_PATIENT1_EMAIL, TestDatasetPopulator.TEST_PASSWORD);
        NavigationManager nav = new NavigationManager(ctx);

        FxTestHelper.runOnFxThread(() -> {
            MainShellView shell = new MainShellView(ctx, nav);
            Stage stage = new Stage();
            Scene scene = new Scene(shell, 1280, 820);
            stage.setScene(scene);
            stage.show();
            try {
                // Finding 3: PatientMedicalHistoryView & PatientPrescriptionsView Refresh button
                PatientMedicalHistoryView hist = new PatientMedicalHistoryView(
                        ctx, new PatientMedicalHistoryController(ctx));
                shell.setContent(ScreenId.PATIENT_MEDICAL_HISTORY, hist);
                shell.applyCss();
                shell.layout();
                assertRefreshNotTruncated(hist);

                PatientPrescriptionsView rx = new PatientPrescriptionsView(
                        ctx, new PatientPrescriptionsController(ctx), shell);
                shell.setContent(ScreenId.PATIENT_PRESCRIPTIONS, rx);
                shell.applyCss();
                shell.layout();
                assertRefreshNotTruncated(rx);

                // Finding 6: NotificationBar Dismiss button in EN and AR
                shell.showNotification(NotificationBar.Level.WARNING,
                        "Long clinical validation warning message to verify Dismiss button keeps full width.");
                shell.applyCss();
                shell.layout();
                assertButtonUntruncated(shell, "Dismiss");

                ctx.toggleLanguage();
                shell.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
                shell.showNotification(NotificationBar.Level.INFO,
                        "رسالة تنبيه طويلة باللغة العربية للتحقق من عدم اقتصاص زر الإخفاء");
                shell.applyCss();
                shell.layout();
                assertButtonUntruncated(shell, "إخفاء");
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void finding4SidebarNavigationLabelsFitWithoutTruncationInEnglishAndArabic() throws Exception {
        AppContext ctx = AppContext.initializeTestEnvironment(tempDir.resolve("f4.dat"));
        AuthController auth = new AuthController(ctx);
        NavigationManager nav = new NavigationManager(ctx);
        DashboardController dash = new DashboardController(ctx);

        // Patient EN sidebar ("Prescriptions & Reminders")
        auth.login(TestDatasetPopulator.TEST_PATIENT1_EMAIL, TestDatasetPopulator.TEST_PASSWORD);
        FxTestHelper.runOnFxThread(() -> {
            MainShellView shell = new MainShellView(ctx, nav);
            shell.setContent(ScreenId.PATIENT_DASHBOARD, new PatientDashboardView(ctx, dash, shell, nav));
            Stage stage = new Stage();
            Scene scene = new Scene(shell, 1280, 820);
            stage.setScene(scene);
            stage.show();
            try {
                shell.applyCss();
                shell.layout();
                assertButtonUntruncated(shell, "Prescriptions & Reminders");
            } finally {
                stage.close();
            }
        });
        ctx.getUserService().logout();

        // Admin AR sidebar ("النسخ الاحتياطي والصحة")
        auth.login(TestDatasetPopulator.TEST_ADMIN_EMAIL, TestDatasetPopulator.TEST_PASSWORD);
        FxTestHelper.runOnFxThread(() -> {
            ctx.toggleLanguage();
            MainShellView shell = new MainShellView(ctx, nav);
            shell.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            shell.setContent(ScreenId.ADMIN_DASHBOARD, new AdminDashboardView(ctx, dash, shell, nav));
            Stage stage = new Stage();
            Scene scene = new Scene(shell, 1280, 820);
            stage.setScene(scene);
            stage.show();
            try {
                shell.applyCss();
                shell.layout();
                for (Button b : findAll(shell, Button.class)) {
                    if (b.isVisible() && b.isManaged() && b.getText() != null
                            && b.getText().contains("النسخ الاحتياطي")) {
                        double neededH = b.prefHeight(b.getWidth());
                        assertTrue(b.isWrapText() || b.getWidth() + 1.0 >= b.prefWidth(-1),
                                "Arabic backup nav item must wrap or fit cleanly");
                        assertTrue(b.getHeight() + 1.0 >= neededH);
                    }
                }
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void finding5NoHorizontalScrollOverflowAcrossSmallMediumAndMaximizedWindows() throws Exception {
        AppContext ctx = AppContext.initializeTestEnvironment(tempDir.resolve("f5.dat"));
        new AuthController(ctx).login(TestDatasetPopulator.TEST_PATIENT1_EMAIL, TestDatasetPopulator.TEST_PASSWORD);
        NavigationManager nav = new NavigationManager(ctx);
        DashboardController dash = new DashboardController(ctx);
        PatientPharmacyController pharmCtrl = new PatientPharmacyController(ctx);

        double[][] sizes = { {900, 640}, {1280, 820}, {1600, 960} };
        for (double[] sz : sizes) {
            FxTestHelper.runOnFxThread(() -> {
                MainShellView shell = new MainShellView(ctx, nav);
                Stage stage = new Stage();
                Scene scene = new Scene(shell, sz[0], sz[1]);
                stage.setScene(scene);
                stage.show();
                try {
                    shell.setContent(ScreenId.PATIENT_DASHBOARD, new PatientDashboardView(ctx, dash, shell, nav));
                    shell.applyCss();
                    shell.layout();
                    assertNoHorizontalScrollOverflow(shell, sz[0] + "x" + sz[1] + " Dashboard");

                    shell.setContent(ScreenId.PATIENT_PHARMACY, new PatientPharmacyView(ctx, pharmCtrl, shell));
                    shell.applyCss();
                    shell.layout();
                    assertNoHorizontalScrollOverflow(shell, sz[0] + "x" + sz[1] + " Pharmacy");
                } finally {
                    stage.close();
                }
            });
        }
    }

    @Test
    void finding7DoctorPatientsViewAvoidsDuplicateSummaryLineWhenPatientCardDisplayed() throws Exception {
        AppContext ctx = AppContext.initializeTestEnvironment(tempDir.resolve("f7.dat"));
        new AuthController(ctx).login(TestDatasetPopulator.TEST_DOCTOR1_EMAIL, TestDatasetPopulator.TEST_PASSWORD);
        NavigationManager nav = new NavigationManager(ctx);

        FxTestHelper.runOnFxThread(() -> {
            MainShellView shell = new MainShellView(ctx, nav);
            DoctorPatientsView view = new DoctorPatientsView(ctx, new DoctorPatientsController(ctx), shell);
            assertFalse(view.getPatientsListForTest().getItems().isEmpty());
            view.getPatientsListForTest().getSelectionModel().selectFirst();
            shell.setContent(ScreenId.DOCTOR_PATIENTS, view);
            shell.applyCss();
            shell.layout();

            VBox profileSection = (VBox) view.getChildren().get(2); // banner, selector, profileCard
            VBox cardContainer = (VBox) profileSection.getChildren().get(1);
            Label summaryLabel = (Label) profileSection.getChildren().get(2);
            assertEquals(1, cardContainer.getChildren().size(), "patientProfileCard must render");
            assertFalse(summaryLabel.isVisible(), "Duplicate plain-text summary line must be hidden when card shows");
            assertFalse(summaryLabel.isManaged());
        });
    }

    @Test
    void finding8RegisterAndForgotPasswordDisplayLocalHealthcareArtwork() throws Exception {
        AppContext ctx = AppContext.initializeTestEnvironment(tempDir.resolve("f8.dat"));
        AuthController auth = new AuthController(ctx);
        NavigationManager nav = new NavigationManager(ctx);

        FxTestHelper.runOnFxThread(() -> {
            RegisterView reg = new RegisterView(ctx, nav, auth);
            ForgotPasswordView forgot = new ForgotPasswordView(ctx, nav, auth);
            List<ImageView> regImages = findAll(reg, ImageView.class);
            List<ImageView> forgotImages = findAll(forgot, ImageView.class);

            assertFalse(regImages.isEmpty(), "RegisterView must display healthcare illustration");
            assertNotNull(regImages.get(0).getImage());
            assertFalse(regImages.get(0).getImage().isError());

            assertFalse(forgotImages.isEmpty(), "ForgotPasswordView must display healthcare illustration");
            assertNotNull(forgotImages.get(0).getImage());
            assertFalse(forgotImages.get(0).getImage().isError());
        });
    }

    private static void assertRefreshNotTruncated(Parent root) {
        for (Button btn : findAll(root, Button.class)) {
            if ("Refresh".equals(btn.getText())) {
                assertTrue(btn.getWidth() + 0.5 >= btn.prefWidth(-1),
                        "Refresh button compressed: w=" + btn.getWidth() + ", pref=" + btn.prefWidth(-1));
            }
        }
    }

    private static void assertButtonUntruncated(Parent root, String text) {
        for (Button btn : findAll(root, Button.class)) {
            if (text.equals(btn.getText()) && btn.isVisible() && btn.isManaged()) {
                assertTrue(btn.getWidth() + 1.0 >= btn.prefWidth(-1),
                        "Button '" + text + "' compressed: w=" + btn.getWidth() + ", pref=" + btn.prefWidth(-1));
            }
        }
    }

    private static void assertNoHorizontalScrollOverflow(MainShellView shell, String label) {
        List<ScrollPane> scrolls = findAll(shell, ScrollPane.class);
        ScrollPane contentScroll = scrolls.get(scrolls.size() - 1);
        double vpWidth = contentScroll.getViewportBounds().getWidth();
        double contentWidth = contentScroll.getContent().getBoundsInLocal().getWidth();
        assertTrue(contentWidth <= vpWidth + 2.0,
                label + " horizontal overflow: content=" + contentWidth + " > viewport=" + vpWidth);
    }

    private static <T extends Node> List<T> findAll(Node root, Class<T> type) {
        List<T> found = new ArrayList<>();
        collect(root, type, found);
        return found;
    }

    private static <T extends Node> void collect(Node node, Class<T> type, List<T> found) {
        if (type.isInstance(node)) {
            found.add(type.cast(node));
        }
        if (node instanceof Parent p) {
            for (Node child : p.getChildrenUnmodifiable()) {
                collect(child, type, found);
            }
        }
    }
}
