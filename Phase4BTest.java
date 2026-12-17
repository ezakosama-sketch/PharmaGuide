package com.pharmaguide360;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pharmaguide360.exceptions.InsufficientStockException;
import com.pharmaguide360.exceptions.UnauthorizedException;
import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.gui.controllers.AuthController;
import com.pharmaguide360.gui.controllers.PatientMedicalHistoryController;
import com.pharmaguide360.gui.controllers.PatientPharmacyController;
import com.pharmaguide360.gui.controllers.PatientPharmacyController.DemoCardScenario;
import com.pharmaguide360.gui.controllers.PatientPharmacyController.PaymentMethodOption;
import com.pharmaguide360.gui.controllers.PatientPrescriptionsController;
import com.pharmaguide360.gui.controllers.PatientPrescriptionsController.StatusFilter;
import com.pharmaguide360.gui.navigation.NavigationManager;
import com.pharmaguide360.gui.navigation.ScreenId;
import com.pharmaguide360.gui.views.MainShellView;
import com.pharmaguide360.gui.views.PatientMedicalHistoryView;
import com.pharmaguide360.gui.views.PatientPharmacyView;
import com.pharmaguide360.gui.views.PatientPrescriptionsView;
import com.pharmaguide360.medical.MedicalHistory;
import com.pharmaguide360.medicines.Medicine;
import com.pharmaguide360.payment.PaymentResult;
import com.pharmaguide360.pharmacy.InventoryItem;
import com.pharmaguide360.pharmacy.Order;
import com.pharmaguide360.pharmacy.OrderStatus;
import com.pharmaguide360.pharmacy.Pharmacy;
import com.pharmaguide360.prescriptions.MedicationReminder;
import com.pharmaguide360.prescriptions.Prescription;
import com.pharmaguide360.prescriptions.PrescriptionItem;
import com.pharmaguide360.storage.SampleData;
import com.pharmaguide360.users.Doctor;
import com.pharmaguide360.users.Patient;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class Phase4BTest {
    @TempDir
    Path tempDir;

    @Test
    void patientMedicalHistoryReadsOwnRecordsAndEnforcesSecurity() throws Exception {
        Path dataFile = tempDir.resolve("history.dat");
        AppContext ctx = AppContext.initialize(dataFile);
        AuthController auth = new AuthController(ctx);
        NavigationManager nav = new NavigationManager(ctx);
        PatientMedicalHistoryController controller = new PatientMedicalHistoryController(ctx);

        // Unauthenticated / Doctor cannot open patient medical history screen or controller
        assertThrows(UnauthorizedException.class, () -> nav.navigateTo(ScreenId.PATIENT_MEDICAL_HISTORY));
        auth.login(SampleData.DOCTOR_EMAIL, SampleData.DOCTOR_PASSWORD);
        assertThrows(UnauthorizedException.class, () -> nav.navigateTo(ScreenId.PATIENT_MEDICAL_HISTORY));
        assertThrows(UnauthorizedException.class, controller::getMyMedicalHistory);
        ctx.getUserService().logout();

        // Patient 1 reads sample history (Penicillin allergy + allergic rhinitis), cannot mutate or read Patient 2
        Patient p1 = (Patient) auth.login(SampleData.PATIENT_EMAIL, SampleData.PATIENT_PASSWORD);
        nav.navigateTo(ScreenId.PATIENT_MEDICAL_HISTORY);
        MedicalHistory h1 = controller.getMyMedicalHistory();
        assertEquals(1, h1.getAllergies().size());
        assertEquals("Penicillin", h1.getAllergies().get(0).getAllergenName());
        assertEquals(1, h1.getPreviousDiseases().size());

        Patient p2 = (Patient) ctx.getUserService().getCurrentUser();
        assertNotNull(p2);
        assertThrows(UnauthorizedException.class,
                () -> ctx.getMedicalRecordService().addAllergy(p1.getId(), "Dust", "Sneeze", "MILD"));
        ctx.getUserService().logout();

        // Patient 2 sees empty history and cannot access Patient 1
        auth.login(SampleData.PATIENT2_EMAIL, SampleData.PATIENT_PASSWORD);
        MedicalHistory h2 = controller.getMyMedicalHistory();
        assertTrue(h2.getAllergies().isEmpty());
        assertTrue(h2.getPreviousDiseases().isEmpty());
        assertThrows(UnauthorizedException.class, () -> ctx.getMedicalRecordService().getHistory(p1.getId()));

        FxTestHelper.runOnFxThread(() -> {
            PatientMedicalHistoryView view = new PatientMedicalHistoryView(ctx, controller);
            assertTrue(view.getAllergiesTable().getItems().isEmpty());
            assertTrue(view.getDiseasesList().getItems().isEmpty());
            assertNotNull(view.getDiseasesList().getPlaceholder());
            ctx.toggleTheme();
            ctx.toggleLanguage();
            view.applyThemeAndText();
            assertNotNull(view);
        });
    }

    @Test
    void prescriptionsAndRemindersSupportCrudStatusFilteringSecurityAndRestart() throws Exception {
        Path dataFile = tempDir.resolve("rx.dat");
        AppContext ctx = AppContext.initialize(dataFile);
        AuthController auth = new AuthController(ctx);
        NavigationManager nav = new NavigationManager(ctx);
        PatientPrescriptionsController rxCtrl = new PatientPrescriptionsController(ctx);

        // Find sample patient1 and doctor1 (sample appointment already links them)
        Patient p1 = (Patient) auth.login(SampleData.PATIENT_EMAIL, SampleData.PATIENT_PASSWORD);
        assertThrows(UnauthorizedException.class, () -> ctx.getPrescriptionService()
                .createPrescription(2, p1.getId(), "unauthorized"));
        ctx.getUserService().logout();

        Doctor doc = (Doctor) auth.login(SampleData.DOCTOR_EMAIL, SampleData.DOCTOR_PASSWORD);
        Medicine para = ctx.getMedicineService().searchMedicineByName("ParaCare").get(0);
        Prescription activeRx = ctx.getPrescriptionService().createPrescription(doc.getId(), p1.getId(), "Take after food");
        PrescriptionItem activeItem = ctx.getPrescriptionService().addPrescriptionItem(
                activeRx.getPrescriptionId(), para.getMedicineId(), "500mg", "twice daily", 5, "after meal");
        ctx.save();
        ctx.getUserService().logout();

        // Patient 1 views active prescription and manages reminders through JavaFX view
        auth.login(SampleData.PATIENT_EMAIL, SampleData.PATIENT_PASSWORD);
        nav.navigateTo(ScreenId.PATIENT_PRESCRIPTIONS);
        assertEquals(1, rxCtrl.getMyPrescriptions(StatusFilter.ACTIVE).size());
        assertEquals(0, rxCtrl.getMyPrescriptions(StatusFilter.EXPIRED).size());

        // Invalid time / inverted dates are rejected
        assertThrows(ValidationException.class, () -> rxCtrl.createReminder(
                activeRx.getPrescriptionId(), activeItem.getItemId(), "bad-time",
                LocalDate.now(), LocalDate.now().plusDays(2)));
        assertThrows(ValidationException.class, () -> rxCtrl.createReminder(
                activeRx.getPrescriptionId(), activeItem.getItemId(), "09:00",
                LocalDate.now().plusDays(5), LocalDate.now()));

        FxTestHelper.runOnFxThread(() -> {
            MainShellView shell = new MainShellView(ctx, nav);
            PatientPrescriptionsView view = new PatientPrescriptionsView(ctx, rxCtrl, shell);
            assertEquals(1, view.getRxTable().getItems().size());
            assertEquals(1, view.getItemsTable().getItems().size());

            view.getTimeField().setText("08:30");
            view.getCreateReminderButton().fire();
            assertEquals(1, view.getRemindersTable().getItems().size());

            MedicationReminder created = view.getRemindersTable().getItems().get(0);
            view.getRemindersTable().getSelectionModel().select(created);
            view.getTimeField().setText("09:45");
            view.getUpdateReminderButton().fire();
            assertEquals("09:45", view.getRemindersTable().getItems().get(0).getReminderTime().toString());

            view.getDisableReminderButton().fire();
            assertFalse(view.getRemindersTable().getItems().get(0).isActive());
        });

        int reminderId = rxCtrl.getMyReminders().get(0).getReminderId();
        ctx.getUserService().logout();

        // Patient 2 cannot read or delete Patient 1's prescriptions or reminders
        auth.login(SampleData.PATIENT2_EMAIL, SampleData.PATIENT_PASSWORD);
        assertTrue(rxCtrl.getMyPrescriptions(StatusFilter.ALL).isEmpty());
        assertThrows(UnauthorizedException.class, () -> rxCtrl.deleteReminder(reminderId));
        ctx.getUserService().logout();

        // Restart persistence check
        AppContext restarted = AppContext.initialize(dataFile);
        new AuthController(restarted).login(SampleData.PATIENT_EMAIL, SampleData.PATIENT_PASSWORD);
        PatientPrescriptionsController rxCtrl2 = new PatientPrescriptionsController(restarted);
        assertEquals(1, rxCtrl2.getMyPrescriptions(StatusFilter.ALL).size());
        assertEquals(1, rxCtrl2.getMyReminders().size());
        rxCtrl2.deleteReminder(reminderId);
        assertTrue(rxCtrl2.getMyReminders().isEmpty());
    }

    @Test
    void pharmacyCartOrderingSimulatedPaymentAndRestartPersistenceWork() throws Exception {
        Path dataFile = tempDir.resolve("pharmacy.dat");
        AppContext ctx = AppContext.initialize(dataFile);
        AuthController auth = new AuthController(ctx);
        NavigationManager nav = new NavigationManager(ctx);
        PatientPharmacyController pharmCtrl = new PatientPharmacyController(ctx);

        auth.login(SampleData.PATIENT_EMAIL, SampleData.PATIENT_PASSWORD);
        nav.navigateTo(ScreenId.PATIENT_PHARMACY);

        List<Pharmacy> pharmacies = pharmCtrl.searchPharmacies("");
        assertEquals(2, pharmacies.size());
        Pharmacy central = pharmacies.get(0);
        Pharmacy north = pharmacies.get(1);
        InventoryItem centralFirst = pharmCtrl.searchPharmacyInventory(central.getPharmacyId(), "").get(0);
        int initialStock = centralFirst.getQuantity();

        // Validation: invalid quantities & exceeding stock & cross-pharmacy cart mixing rejected
        assertThrows(ValidationException.class,
                () -> pharmCtrl.addToCart(central.getPharmacyId(), centralFirst.getMedicineId(), "0"));
        assertThrows(InsufficientStockException.class,
                () -> pharmCtrl.addToCart(central.getPharmacyId(), centralFirst.getMedicineId(),
                        String.valueOf(initialStock + 5)));

        pharmCtrl.addToCart(central.getPharmacyId(), centralFirst.getMedicineId(), "2");
        assertThrows(ValidationException.class,
                () -> pharmCtrl.addToCart(north.getPharmacyId(), centralFirst.getMedicineId(), "1"));

        pharmCtrl.updateCartQuantity(centralFirst.getMedicineId(), "3");
        assertEquals(centralFirst.getPrice().multiply(BigDecimal.valueOf(3)), pharmCtrl.getCartTotal());

        // Place & confirm order via controller, test failed cash & failed demo card, then successful payment
        Order order = pharmCtrl.placeOrderFromCart(true);
        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
        assertEquals(initialStock, centralFirst.getQuantity(), "stock untouched until payment succeeds");

        PaymentResult lowCash = pharmCtrl.payOrderCash(order.getOrderId(), "0.50");
        assertFalse(lowCash.isSuccess());
        assertEquals(OrderStatus.CONFIRMED, order.getStatus());

        PaymentResult declinedCard = pharmCtrl.payOrderSimulatedCard(
                order.getOrderId(), "Alex Patient", DemoCardScenario.DECLINED);
        assertFalse(declinedCard.isSuccess());
        assertEquals(OrderStatus.CONFIRMED, order.getStatus());

        PaymentResult approvedCard = pharmCtrl.payOrderSimulatedCard(
                order.getOrderId(), "Alex Patient", DemoCardScenario.APPROVED);
        assertTrue(approvedCard.isSuccess());
        assertEquals(OrderStatus.PROCESSING, order.getStatus());
        assertTrue(order.isPaid());
        assertEquals("ELECTRONIC", order.getPaymentMethod());
        assertFalse(approvedCard.getMessage().contains("4242 4242"));
        assertEquals(initialStock - 3, centralFirst.getQuantity());
        assertThrows(ValidationException.class, () -> pharmCtrl.cancelOrder(order.getOrderId()));

        // Interactive JavaFX view test: add item, place+confirm, pay via simulated cash
        FxTestHelper.runOnFxThread(() -> {
            MainShellView shell = new MainShellView(ctx, nav);
            PatientPharmacyView view = new PatientPharmacyView(ctx, pharmCtrl, shell);
            view.getQtyField().setText("2");
            view.getAddToCartButton().fire();
            assertEquals(1, view.getCartTable().getItems().size());

            view.getPlaceConfirmOrderButton().fire();
            assertTrue(view.getCartTable().getItems().isEmpty());
            assertEquals(2, view.getOrdersTable().getItems().size());

            view.getMethodBox().setValue(PaymentMethodOption.CASH);
            view.getCashField().setText("500.00");
            view.getPayOrderButton().fire();

            Order latest = view.getOrdersTable().getItems().get(1);
            assertEquals(OrderStatus.PROCESSING, latest.getStatus());
            assertEquals("CASH", latest.getPaymentMethod());
        });

        ctx.getUserService().logout();

        // Restart persistence verification
        AppContext restarted = AppContext.initialize(dataFile);
        new AuthController(restarted).login(SampleData.PATIENT_EMAIL, SampleData.PATIENT_PASSWORD);
        PatientPharmacyController pharmCtrl2 = new PatientPharmacyController(restarted);
        assertEquals(2, pharmCtrl2.getMyOrders().size());
        assertEquals(initialStock - 5,
                pharmCtrl2.searchPharmacyInventory(central.getPharmacyId(), "").get(0).getQuantity());
    }
}
