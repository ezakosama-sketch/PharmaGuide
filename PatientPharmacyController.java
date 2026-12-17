package com.pharmaguide360.gui.controllers;

import com.pharmaguide360.exceptions.InsufficientStockException;
import com.pharmaguide360.exceptions.UnauthorizedException;
import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.medicines.Medicine;
import com.pharmaguide360.payment.CashPayment;
import com.pharmaguide360.payment.ElectronicPayment;
import com.pharmaguide360.payment.PaymentResult;
import com.pharmaguide360.pharmacy.InventoryItem;
import com.pharmaguide360.pharmacy.Order;
import com.pharmaguide360.pharmacy.Pharmacy;
import com.pharmaguide360.users.Patient;
import com.pharmaguide360.users.User;
import com.pharmaguide360.users.UserRole;
import com.pharmaguide360.utilities.InputValidator;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Mediates Patient pharmacy browsing, stock-validated shopping cart, order lifecycle,
 * and simulated cash/demo-card checkout via {@link com.pharmaguide360.services.PharmacyService}.
 */
public class PatientPharmacyController {
    public enum PaymentMethodOption {
        CASH, ELECTRONIC
    }

    public enum DemoCardScenario {
        APPROVED("4242 4242 4242 4242"),
        DECLINED("4000 0000 0000 0000");

        private final String syntheticToken;

        DemoCardScenario(String syntheticToken) {
            this.syntheticToken = syntheticToken;
        }

        public String getSyntheticToken() {
            return syntheticToken;
        }
    }

    public record CartLine(
            int medicineId,
            String medicineName,
            BigDecimal unitPrice,
            int quantity,
            BigDecimal subtotal) {
    }

    private final AppContext context;
    private final Map<Integer, Integer> cartQuantities = new LinkedHashMap<>();
    private Integer cartPharmacyId;
    private Integer cartOwnerPatientId;

    public PatientPharmacyController(AppContext context) {
        this.context = context;
        this.context.getSessionContext().addOnClearListener(this::clearCart);
    }

    private Patient requirePatient() {
        User current = context.getSessionContext().getCurrentUser();
        if (!(current instanceof Patient patient) || current.getRole() != UserRole.PATIENT || !current.isActive()) {
            throw new UnauthorizedException("Patient role required.");
        }
        if (cartOwnerPatientId != null && !cartOwnerPatientId.equals(patient.getId())) {
            clearCart();
        }
        return patient;
    }

    public List<Pharmacy> searchPharmacies(String keyword) {
        requirePatient();
        return context.getPharmacyService().searchPharmacy(keyword).stream()
                .filter(Pharmacy::isActive)
                .toList();
    }

    public List<InventoryItem> searchPharmacyInventory(int pharmacyId, String keyword) {
        requirePatient();
        Pharmacy pharmacy = context.getPharmacyService().getPharmacyById(pharmacyId);
        if (!pharmacy.isActive()) {
            throw new ValidationException("This pharmacy is currently inactive.");
        }
        if (keyword == null || keyword.isBlank()) {
            return pharmacy.getInventory();
        }
        return context.getPharmacyService().searchMedicineInPharmacy(pharmacyId, keyword);
    }

    public Medicine getMedicineDetails(int medicineId) {
        requirePatient();
        return context.getMedicineService().getMedicineDetails(medicineId);
    }

    public Map<Integer, String> getMedicineNamesById() {
        requirePatient();
        Map<Integer, String> map = new LinkedHashMap<>();
        for (Medicine m : context.getMedicineService().getAllMedicines()) {
            map.put(m.getMedicineId(), m.getName());
        }
        return map;
    }

    public Integer getCartPharmacyId() {
        return cartPharmacyId;
    }

    public Integer getCartOwnerPatientId() {
        return cartOwnerPatientId;
    }

    public void addToCart(int pharmacyId, int medicineId, String rawQuantity) {
        Patient patient = requirePatient();
        int quantity = InputValidator.parseInt("Quantity", rawQuantity);
        InputValidator.requirePositive("Quantity", quantity);
        if (cartPharmacyId != null && !cartPharmacyId.equals(pharmacyId) && !cartQuantities.isEmpty()) {
            throw new ValidationException(context.tr("pharm.pharmacySwitchBlocked"));
        }
        int newQty = cartQuantities.getOrDefault(medicineId, 0) + quantity;
        verifyStock(pharmacyId, medicineId, newQty);
        cartOwnerPatientId = patient.getId();
        cartPharmacyId = pharmacyId;
        cartQuantities.put(medicineId, newQty);
    }

    public void updateCartQuantity(int medicineId, String rawQuantity) {
        requirePatient();
        if (cartPharmacyId == null || !cartQuantities.containsKey(medicineId)) {
            throw new ValidationException(context.tr("pharm.selectCartItemFirst"));
        }
        int newQty = InputValidator.parseInt("Quantity", rawQuantity);
        InputValidator.requirePositive("Quantity", newQty);
        verifyStock(cartPharmacyId, medicineId, newQty);
        cartQuantities.put(medicineId, newQty);
    }

    public void removeFromCart(int medicineId) {
        requirePatient();
        cartQuantities.remove(medicineId);
        if (cartQuantities.isEmpty()) {
            cartPharmacyId = null;
        }
    }

    public void clearCart() {
        cartQuantities.clear();
        cartPharmacyId = null;
        cartOwnerPatientId = null;
    }

    public List<CartLine> getCartLines() {
        requirePatient();
        if (cartPharmacyId == null || cartQuantities.isEmpty()) {
            return List.of();
        }
        Pharmacy pharmacy = context.getPharmacyService().getPharmacyById(cartPharmacyId);
        if (!pharmacy.isActive()) {
            clearCart();
            return List.of();
        }
        List<CartLine> lines = new ArrayList<>();
        for (Map.Entry<Integer, Integer> entry : cartQuantities.entrySet()) {
            int medId = entry.getKey();
            int qty = entry.getValue();
            InventoryItem item = pharmacy.searchMedicine(medId).orElse(null);
            if (item == null) {
                continue;
            }
            String medName = "#" + medId;
            try {
                medName = context.getMedicineService().getMedicineDetails(medId).getName();
            } catch (RuntimeException ignored) {
                // Keep fallback id display.
            }
            BigDecimal subtotal = item.getPrice().multiply(BigDecimal.valueOf(qty));
            lines.add(new CartLine(medId, medName, item.getPrice(), qty, subtotal));
        }
        return lines;
    }

    public BigDecimal getCartTotal() {
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        for (CartLine line : getCartLines()) {
            total = total.add(line.subtotal());
        }
        return total;
    }

    public Order placeOrderFromCart(boolean confirmImmediately) {
        Patient patient = requirePatient();
        if (cartPharmacyId == null || cartQuantities.isEmpty()) {
            throw new ValidationException(context.tr("pharm.cartEmpty"));
        }
        Order order = context.getPharmacyService().createOrder(
                patient.getId(), cartPharmacyId, new LinkedHashMap<>(cartQuantities));
        if (confirmImmediately) {
            context.getPharmacyService().confirmOrder(order.getOrderId());
        }
        clearCart();
        persist();
        return order;
    }

    public List<Order> getMyOrders() {
        Patient patient = requirePatient();
        return context.getPharmacyService().getPatientOrders(patient.getId());
    }

    public Order confirmOrder(int orderId) {
        Patient patient = requirePatient();
        Order order = context.getPharmacyService().getOrderById(orderId);
        if (order.getPatientId() != patient.getId()) {
            throw new UnauthorizedException("Patients can only confirm their own orders.");
        }
        Order updated = context.getPharmacyService().confirmOrder(orderId);
        persist();
        return updated;
    }

    public Order cancelOrder(int orderId) {
        Patient patient = requirePatient();
        Order order = context.getPharmacyService().getOrderById(orderId);
        if (order.getPatientId() != patient.getId()) {
            throw new UnauthorizedException("Patients can only cancel their own orders.");
        }
        Order updated = context.getPharmacyService().cancelOrder(orderId);
        persist();
        return updated;
    }

    public PaymentResult payOrderCash(int orderId, String rawCashTendered) {
        Patient patient = requirePatient();
        Order order = context.getPharmacyService().getOrderById(orderId);
        if (order.getPatientId() != patient.getId()) {
            throw new UnauthorizedException("Patients can only pay their own orders.");
        }
        BigDecimal tendered = InputValidator.parseMoney("Cash tendered", rawCashTendered);
        PaymentResult result = context.getPharmacyService().processPayment(orderId, new CashPayment(tendered));
        if (result.isSuccess()) {
            persist();
        }
        return result;
    }

    public PaymentResult payOrderSimulatedCard(int orderId, String payerLabel, DemoCardScenario scenario) {
        Patient patient = requirePatient();
        Order order = context.getPharmacyService().getOrderById(orderId);
        if (order.getPatientId() != patient.getId()) {
            throw new UnauthorizedException("Patients can only pay their own orders.");
        }
        DemoCardScenario chosen = scenario == null ? DemoCardScenario.APPROVED : scenario;
        ElectronicPayment strategy = new ElectronicPayment(payerLabel, chosen.getSyntheticToken());
        PaymentResult result = context.getPharmacyService().processPayment(orderId, strategy);
        if (result.isSuccess()) {
            persist();
        }
        return result;
    }

    private void verifyStock(int pharmacyId, int medicineId, int requestedQty) {
        Pharmacy pharmacy = context.getPharmacyService().getPharmacyById(pharmacyId);
        if (!pharmacy.isActive()) {
            throw new ValidationException("Cannot order from an inactive pharmacy.");
        }
        InventoryItem item = pharmacy.searchMedicine(medicineId).orElseThrow(() ->
                new ValidationException("Medicine #" + medicineId + " is not stocked in this pharmacy."));
        if (requestedQty > item.getQuantity()) {
            throw new InsufficientStockException(medicineId, requestedQty, item.getQuantity());
        }
    }

    private void persist() {
        try {
            context.save();
        } catch (IOException e) {
            throw new ValidationException("Failed to save data: " + e.getMessage());
        }
    }
}
