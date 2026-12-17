package com.pharmaguide360;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.gui.controllers.AdminCatalogController;
import com.pharmaguide360.gui.controllers.AdminDoctorsController;
import com.pharmaguide360.gui.controllers.AdminGovernanceController;
import com.pharmaguide360.gui.controllers.AdminPharmacyOperationsController;
import com.pharmaguide360.gui.controllers.AdminUsersController;
import com.pharmaguide360.gui.controllers.AuthController;
import com.pharmaguide360.gui.controllers.DashboardController;
import com.pharmaguide360.gui.navigation.NavigationManager;
import com.pharmaguide360.gui.theme.Language;
import com.pharmaguide360.gui.views.AdminDashboardView;
import com.pharmaguide360.gui.views.AdminDoctorsView;
import com.pharmaguide360.gui.views.AdminInventoryView;
import com.pharmaguide360.gui.views.AdminReportsView;
import com.pharmaguide360.gui.views.AdminUsersView;
import com.pharmaguide360.gui.views.DoctorDashboardView;
import com.pharmaguide360.gui.views.MainShellView;
import com.pharmaguide360.gui.views.PatientDashboardView;
import com.pharmaguide360.medicines.Medicine;
import com.pharmaguide360.payment.PaymentResult;
import com.pharmaguide360.pharmacy.Order;
import com.pharmaguide360.pharmacy.OrderItem;
import com.pharmaguide360.pharmacy.OrderStatus;
import com.pharmaguide360.pharmacy.Pharmacy;
import com.pharmaguide360.security.SessionContext;
import com.pharmaguide360.services.AdminAnalyticsService;
import com.pharmaguide360.services.AdminAnalyticsService.AnalyticsSnapshot;
import com.pharmaguide360.services.AdminAnalyticsService.TopMedicineRow;
import com.pharmaguide360.storage.Database;
import com.pharmaguide360.storage.TestDatasetPopulator;
import com.pharmaguide360.users.Admin;
import com.pharmaguide360.users.Patient;
import com.pharmaguide360.utilities.InputValidator;
import com.pharmaguide360.utilities.PasswordUtil;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class Stage1FixesTest {
    @TempDir
    Path tempDir;

    @Test
    void resetTestEnvironmentRejectsProductionAndEscapingPathsAndPreservesOriginalData() throws Exception {
        Path prodDat = Paths.get("data", "pharmaguide360.dat");
        Path prodBak = Paths.get("data", "pharmaguide360.dat.bak");
        String hashBeforeDat = Files.exists(prodDat) ? sha256(prodDat) : null;
        String hashBeforeBak = Files.exists(prodBak) ? sha256(prodBak) : null;

        Path isoRoot = tempDir.resolve("test-environment");
        Path outsideFile = tempDir.resolve("outside.dat");
        Path traversal = isoRoot.resolve("../pharmaguide360.dat");
        Path nonDat = isoRoot.resolve("not-dat.txt");

        assertThrows(ValidationException.class, () ->
                AppContext.resetTestEnvironment(isoRoot, prodDat));
        assertThrows(ValidationException.class, () ->
                AppContext.resetTestEnvironment(isoRoot, prodBak));
        assertThrows(ValidationException.class, () ->
                AppContext.resetTestEnvironment(isoRoot, outsideFile));
        assertThrows(ValidationException.class, () ->
                AppContext.resetTestEnvironment(isoRoot, traversal));
        assertThrows(ValidationException.class, () ->
                AppContext.resetTestEnvironment(isoRoot, nonDat));

        Path isoTarget = isoRoot.resolve("pharmaguide360-test.dat");
        AppContext initial = AppContext.initializeTestEnvironment(isoTarget);
        new AuthController(initial).registerPatient(
                "Temporary Extra", "temp.extra@test.pg360.com", "TestPass!2026",
                "+962790999888", LocalDate.of(1995, 2, 2), "Male", "Temp Rd");
        initial.save();
        new AuthController(initial).login(TestDatasetPopulator.TEST_ADMIN_EMAIL, TestDatasetPopulator.TEST_PASSWORD);
        assertEquals(10, initial.getUserService().getAllUsers().size());

        AppContext reset = AppContext.resetTestEnvironment(isoRoot, isoTarget);
        new AuthController(reset).login(TestDatasetPopulator.TEST_ADMIN_EMAIL, TestDatasetPopulator.TEST_PASSWORD);
        assertEquals(9, reset.getUserService().getAllUsers().size());
        assertTrue(Files.exists(isoTarget));

        if (hashBeforeDat != null) {
            assertEquals(hashBeforeDat, sha256(prodDat));
        }
        if (hashBeforeBak != null) {
            assertEquals(hashBeforeBak, sha256(prodBak));
        }
    }

    @Test
    void analyticsTracksOrdersByDateSortsTopMedicinesDescendingAndExcludesCancelledPaidOrders() {
        Database db = new Database();
        SessionContext session = new SessionContext();
        String salt = PasswordUtil.generateSalt();
        Admin admin = new Admin(1, "Admin", "admin@a.com", "+962790000001",
                PasswordUtil.hashPassword("Pass1234", salt), salt, "SUPER");
        Patient pat = new Patient(2, "Patient", "pat@a.com", "+962790000002",
                PasswordUtil.hashPassword("Pass1234", salt), salt,
                LocalDate.of(1995, 1, 1), "Male", "Amman");
        db.getUsers().put(admin.getId(), admin);
        db.getUsers().put(pat.getId(), pat);
        session.setCurrentUser(admin);

        Medicine m1 = new Medicine(101, "AlphaMed", "desc", "1 tab");
        Medicine m2 = new Medicine(102, "BetaMed", "desc", "1 tab");
        Medicine m3 = new Medicine(103, "GammaMed", "desc", "1 tab");
        db.getMedicines().put(m1.getMedicineId(), m1);
        db.getMedicines().put(m2.getMedicineId(), m2);
        db.getMedicines().put(m3.getMedicineId(), m3);

        Pharmacy pharm = new Pharmacy(1, "City Pharm", "Main St", "+962790000099");
        db.getPharmacies().put(pharm.getPharmacyId(), pharm);

        LocalDate d1 = LocalDate.of(2026, 12, 1);
        LocalDate d2 = LocalDate.of(2026, 12, 5);

        // Paid completed order: m2 x5 ($50) + m3 x2 ($20) = $70 on d1
        Order o1 = new Order(1, pat.getId(), pharm.getPharmacyId(), LocalDateTime.of(2026, 12, 1, 10, 0));
        o1.addItem(new OrderItem(m2.getMedicineId(), 5, new BigDecimal("10.00")));
        o1.addItem(new OrderItem(m3.getMedicineId(), 2, new BigDecimal("10.00")));
        o1.confirmOrder();
        o1.markPaid(PaymentResult.success("CASH", "CASH-1", new BigDecimal("70.00"), BigDecimal.ZERO, "Paid"));
        o1.updateStatus(OrderStatus.PROCESSING);
        o1.updateStatus(OrderStatus.COMPLETED);

        // Second valid order on d2: m1 x3 ($30), m3 x3 ($30) => m3 total=5 across 2 orders, m2 total=5 across 1 order
        Order o2 = new Order(2, pat.getId(), pharm.getPharmacyId(), LocalDateTime.of(2026, 12, 5, 12, 0));
        o2.addItem(new OrderItem(m1.getMedicineId(), 3, new BigDecimal("10.00")));
        o2.addItem(new OrderItem(m3.getMedicineId(), 3, new BigDecimal("10.00")));
        o2.confirmOrder();
        o2.markPaid(PaymentResult.success("CARD", "REF-2", new BigDecimal("60.00"), BigDecimal.ZERO, "Paid"));

        // Edge cancelled order that had a payment reference recorded prior to cancellation must NOT count
        Order oCancelledPaid = new Order(3, pat.getId(), pharm.getPharmacyId(), LocalDateTime.of(2026, 12, 5, 14, 0));
        oCancelledPaid.addItem(new OrderItem(m1.getMedicineId(), 50, new BigDecimal("10.00")));
        oCancelledPaid.confirmOrder();
        oCancelledPaid.markPaid(PaymentResult.success("CARD", "REF-3", new BigDecimal("500.00"), BigDecimal.ZERO, "Paid"));
        oCancelledPaid.cancelOrder();

        db.getOrders().put(o1.getOrderId(), o1);
        db.getOrders().put(o2.getOrderId(), o2);
        db.getOrders().put(oCancelledPaid.getOrderId(), oCancelledPaid);

        AdminAnalyticsService analytics = new AdminAnalyticsService(db, session);
        AnalyticsSnapshot snap = analytics.computeSnapshot(null, null);

        assertEquals(3, snap.totalOrders());
        assertEquals(2, snap.paidOrdersCount());
        assertEquals(new BigDecimal("130.00"), snap.totalPaidRevenue());
        assertEquals(1, snap.ordersByDate().get(d1));
        assertEquals(2, snap.ordersByDate().get(d2));
        assertEquals(List.of(d1, d2), List.copyOf(snap.ordersByDate().keySet()));

        // m3: 5 units in 2 orders (1st); m2: 5 units in 1 order (2nd); m1: 3 units in 1 order (3rd)
        List<TopMedicineRow> top = snap.topMedicines();
        assertEquals(3, top.size());
        assertEquals(m3.getMedicineId(), top.get(0).medicineId());
        assertEquals(5, top.get(0).totalUnitsOrdered());
        assertEquals(2, top.get(0).orderCount());
        assertEquals(m2.getMedicineId(), top.get(1).medicineId());
        assertEquals(5, top.get(1).totalUnitsOrdered());
        assertEquals(1, top.get(1).orderCount());
        assertEquals(m1.getMedicineId(), top.get(2).medicineId());
        assertEquals(3, top.get(2).totalUnitsOrdered());

        // Date filter excludes d1 and leaves o2 revenue $60
        AnalyticsSnapshot filtered = analytics.computeSnapshot(d2, d2);
        assertEquals(2, filtered.totalOrders());
        assertEquals(1, filtered.paidOrdersCount());
        assertEquals(new BigDecimal("60.00"), filtered.totalPaidRevenue());

        assertThrows(ValidationException.class, () -> analytics.computeSnapshot(d2, d1));
    }

    @Test
    void togglingLanguageUpdatesChartsLabelsAndParseMoneyValidation() throws Exception {
        FxTestHelper.ensureToolkit();
        Path testDb = tempDir.resolve("test-environment/ui-lang.dat");
        AppContext ctx = AppContext.initializeTestEnvironment(testDb);
        AuthController auth = new AuthController(ctx);
        NavigationManager nav = new NavigationManager(ctx);
        AdminGovernanceController govCtrl = new AdminGovernanceController(ctx);
        DashboardController dashCtrl = new DashboardController(ctx);
        AdminUsersController usersCtrl = new AdminUsersController(ctx);
        AdminDoctorsController docsCtrl = new AdminDoctorsController(ctx);
        AdminPharmacyOperationsController opsCtrl = new AdminPharmacyOperationsController(ctx);
        AdminCatalogController catCtrl = new AdminCatalogController(ctx);
        assertNotNull(catCtrl);

        FxTestHelper.runOnFxThread(() -> {
            MainShellView shell = new MainShellView(ctx, nav);

            // Patient chart & card switch EN -> AR
            auth.login(TestDatasetPopulator.TEST_PATIENT1_EMAIL, TestDatasetPopulator.TEST_PASSWORD);
            PatientDashboardView patDash = new PatientDashboardView(ctx, dashCtrl, shell, nav);
            VBox firstStat = (VBox) patDash.getStatsRowForTest().getChildren().get(0);
            HBox statTopRow = (HBox) firstStat.getChildren().get(0);
            String enPatTitle = ((Label) statTopRow.getChildren().get(0)).getText();
            assertEquals(ctx.tr("patient.stat.appointments"), enPatTitle);

            // Doctor chart & unit switch
            auth.login(TestDatasetPopulator.TEST_DOCTOR1_EMAIL, TestDatasetPopulator.TEST_PASSWORD);
            DoctorDashboardView docDash = new DoctorDashboardView(ctx, dashCtrl, shell, nav);

            // Admin Reports charts localization
            auth.login(TestDatasetPopulator.TEST_ADMIN_EMAIL, TestDatasetPopulator.TEST_PASSWORD);
            AdminDashboardView admDash = new AdminDashboardView(ctx, dashCtrl, shell, nav);
            AdminReportsView reportsView = new AdminReportsView(ctx, govCtrl);

            XYChart.Series<String, Number> enBar = reportsView.getActivityChartForTest().getData().get(0);
            assertEquals("Users", enBar.getData().get(0).getXValue());
            assertEquals(2, reportsView.getTrendChartForTest().getData().size());
            assertEquals("Appointments", reportsView.getTrendChartForTest().getData().get(0).getName());
            assertEquals("Orders", reportsView.getTrendChartForTest().getData().get(1).getName());

            ctx.toggleLanguage();
            assertEquals(Language.AR, ctx.getLanguage());
            patDash.applyThemeAndText();
            docDash.applyThemeAndText();
            admDash.applyThemeAndText();
            reportsView.applyThemeAndText();

            XYChart.Series<String, Number> arBar = reportsView.getActivityChartForTest().getData().get(0);
            assertNotEquals("Users", arBar.getData().get(0).getXValue());
            assertEquals(ctx.tr("adm.reports.chart.users"), arBar.getData().get(0).getXValue());
            assertEquals(ctx.tr("adm.reports.apptSeries"),
                    reportsView.getTrendChartForTest().getData().get(0).getName());
            assertEquals(ctx.tr("adm.reports.orderSeries"),
                    reportsView.getTrendChartForTest().getData().get(1).getName());

            // Verify InputValidator.parseMoney rejects invalid & negative money cleanly
            assertThrows(ValidationException.class, () -> InputValidator.parseMoney("Fee", "not-money"));
            assertThrows(ValidationException.class, () -> InputValidator.parseMoney("Fee", "-10"));

            AdminUsersView usersView = new AdminUsersView(ctx, usersCtrl, shell);
            AdminDoctorsView doctorsView = new AdminDoctorsView(ctx, docsCtrl, shell);
            AdminInventoryView invView = new AdminInventoryView(ctx, opsCtrl, shell);
            assertFalse(usersView.getUsersTableForTest().getItems().isEmpty());
            assertFalse(doctorsView.getDoctorsTableForTest().getItems().isEmpty());
            assertNotNull(invView.getInventoryTableForTest());
        });
    }

    private static String sha256(Path file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] bytes = Files.readAllBytes(file);
        return HexFormat.of().withUpperCase().formatHex(digest.digest(bytes));
    }
}
