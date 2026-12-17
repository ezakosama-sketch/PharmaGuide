package com.pharmaguide360.services;

import com.pharmaguide360.exceptions.InsufficientStockException;
import com.pharmaguide360.exceptions.MedicineNotFoundException;
import com.pharmaguide360.exceptions.UnauthorizedException;
import com.pharmaguide360.exceptions.UserNotFoundException;
import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.medicines.Medicine;
import com.pharmaguide360.payment.PaymentResult;
import com.pharmaguide360.payment.PaymentStrategy;
import com.pharmaguide360.pharmacy.InventoryItem;
import com.pharmaguide360.pharmacy.Order;
import com.pharmaguide360.pharmacy.OrderItem;
import com.pharmaguide360.pharmacy.OrderStatus;
import com.pharmaguide360.pharmacy.Pharmacy;
import com.pharmaguide360.security.AuthorizationGuard;
import com.pharmaguide360.security.SessionContext;
import com.pharmaguide360.storage.Database;
import com.pharmaguide360.users.Patient;
import com.pharmaguide360.users.User;
import com.pharmaguide360.users.UserRole;
import com.pharmaguide360.utilities.InputValidator;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Pharmacy search, inventory and order handling.
 *
 * <p>Order workflow: createOrder (PENDING, stock checked, nothing deducted) -> confirmOrder (CONFIRMED,
 * stock checked again) -> processPayment (payment through a {@link PaymentStrategy}; only when the
 * payment succeeds is the stock deducted and the status becomes PROCESSING) -> completeOrder (COMPLETED).
 * Orders can be cancelled while they are PENDING or CONFIRMED, i.e. before any stock was deducted.
 */
public class PharmacyService {
    private final Database db;
    private final Clock clock;
    private final AuthorizationGuard guard;
    private final AuditService audit;

    public PharmacyService(Database db) {
        this(db, Clock.systemDefaultZone());
    }

    public PharmacyService(Database db, Clock clock) {
        this.db = db;
        this.clock = clock;
        this.guard = AuthorizationGuard.unenforced(db);
        this.audit = new AuditService(db, clock, null);
    }

    public PharmacyService(Database db, SessionContext session) {
        this(db, Clock.systemDefaultZone(), session);
    }

    public PharmacyService(Database db, Clock clock, SessionContext session) {
        this.db = db;
        this.clock = clock;
        this.guard = AuthorizationGuard.enforced(db, session);
        this.audit = new AuditService(db, clock, session);
    }

    public List<Pharmacy> getAllPharmacies() {
        guard.requireAuthenticated();
        return new ArrayList<>(db.getPharmacies().values());
    }

    public Pharmacy getPharmacyById(int pharmacyId) {
        guard.requireAuthenticated();
        Pharmacy pharmacy = db.getPharmacies().get(pharmacyId);
        if (pharmacy == null) {
            throw new ValidationException("Pharmacy not found with id: " + pharmacyId);
        }
        return pharmacy;
    }

    /** Case-insensitive search in pharmacy name and address (blank = all permitted pharmacies). */
    public List<Pharmacy> searchPharmacy(String keyword) {
        User caller = guard.requireAuthenticated();
        boolean includeInactive = caller == null || caller.getRole() == UserRole.ADMIN;
        String needle = keyword == null ? "" : keyword.trim().toLowerCase();
        List<Pharmacy> result = new ArrayList<>();
        for (Pharmacy p : db.getPharmacies().values()) {
            if (!includeInactive && !p.isActive()) {
                continue;
            }
            if (needle.isEmpty() || p.getName().toLowerCase().contains(needle)
                    || p.getAddress().toLowerCase().contains(needle)) {
                result.add(p);
            }
        }
        return result;
    }

    /** Inventory lines of one pharmacy whose medicine name or ingredient contains the keyword. */
    public List<InventoryItem> searchMedicineInPharmacy(int pharmacyId, String keyword) {
        User caller = guard.requireAuthenticated();
        Pharmacy pharmacy = getPharmacyById(pharmacyId);
        if (caller != null && caller.getRole() != UserRole.ADMIN && !pharmacy.isActive()) {
            throw new ValidationException("Cannot search inventory of an inactive pharmacy.");
        }
        String needle = InputValidator.requireNonBlank("Search text", keyword).toLowerCase();
        List<InventoryItem> result = new ArrayList<>();
        for (InventoryItem item : pharmacy.getInventory()) {
            Medicine medicine = db.getMedicines().get(item.getMedicineId());
            if (medicine != null && (medicine.getName().toLowerCase().contains(needle)
                    || medicine.getActiveIngredients().stream()
                            .anyMatch(i -> i.getName().toLowerCase().contains(needle)))) {
                result.add(item);
            }
        }
        return result;
    }

    /** True when the active pharmacy stocks the medicine with at least the requested quantity. */
    public boolean checkMedicineAvailability(int pharmacyId, int medicineId, int quantity) {
        guard.requireAuthenticated();
        InputValidator.requirePositive("Quantity", quantity);
        Pharmacy pharmacy = getPharmacyById(pharmacyId);
        if (!pharmacy.isActive()) {
            return false;
        }
        return pharmacy.searchMedicine(medicineId)
                .map(i -> i.getQuantity() >= quantity).orElse(false);
    }

    /** Active pharmacies that currently have the medicine in stock. */
    public List<Pharmacy> findPharmaciesWithMedicine(int medicineId) {
        guard.requireAuthenticated();
        List<Pharmacy> result = new ArrayList<>();
        for (Pharmacy p : db.getPharmacies().values()) {
            if (p.isActive() && p.searchMedicine(medicineId).map(InventoryItem::isAvailable).orElse(false)) {
                result.add(p);
            }
        }
        return result;
    }

    public Pharmacy addPharmacy(String name, String address, String phone) {
        guard.requireRole(UserRole.ADMIN);
        Pharmacy pharmacy = new Pharmacy(db.getIdGenerator().nextId("pharmacy"), name, address, phone);
        db.getPharmacies().put(pharmacy.getPharmacyId(), pharmacy);
        audit.record("PHARMACY_CREATE", "Pharmacy", pharmacy.getPharmacyId(),
                "Created pharmacy " + pharmacy.getName(), true);
        return pharmacy;
    }

    /** Updates a pharmacy's details (administrator operation). */
    public Pharmacy updatePharmacy(int pharmacyId, String name, String address, String phone) {
        guard.requireRole(UserRole.ADMIN);
        Pharmacy pharmacy = getPharmacyById(pharmacyId);
        pharmacy.updateDetails(name, address, phone);
        audit.record("PHARMACY_UPDATE", "Pharmacy", pharmacyId,
                "Updated pharmacy " + pharmacy.getName(), true);
        return pharmacy;
    }

    /** Activates or deactivates a pharmacy (administrator operation). */
    public Pharmacy setPharmacyActive(int pharmacyId, boolean active) {
        guard.requireRole(UserRole.ADMIN);
        Pharmacy pharmacy = getPharmacyById(pharmacyId);
        pharmacy.setActive(active);
        audit.record(active ? "PHARMACY_ACTIVATE" : "PHARMACY_DEACTIVATE", "Pharmacy", pharmacyId,
                (active ? "Activated " : "Deactivated ") + pharmacy.getName(), true);
        return pharmacy;
    }

    /** Creates or updates the stock line of a medicine (administrator operation). */
    public InventoryItem updateInventory(int pharmacyId, int medicineId, int quantity, BigDecimal price,
                                         int minimumStock) {
        guard.requireRole(UserRole.ADMIN);
        Pharmacy pharmacy = getPharmacyById(pharmacyId);
        if (!db.getMedicines().containsKey(medicineId)) {
            throw new MedicineNotFoundException(medicineId);
        }
        int committedQty = getActiveUnpaidDemand(pharmacyId, medicineId);
        if (quantity < committedQty) {
            audit.record("INVENTORY_UPDATE_FAILED", "Inventory", medicineId,
                    "Rejected stock reduction to " + quantity + " below active demand " + committedQty
                            + " at pharmacy #" + pharmacyId, false);
            throw new ValidationException("Stock quantity (" + quantity
                    + ") cannot be reduced below active pending/confirmed order demand (" + committedQty + ").");
        }
        InventoryItem existing = pharmacy.searchMedicine(medicineId).orElse(null);
        if (existing == null) {
            InventoryItem created = new InventoryItem(db.getIdGenerator().nextId("inventory"), medicineId,
                    quantity, price, minimumStock);
            pharmacy.addInventoryItem(created);
            audit.record("INVENTORY_ADD", "Inventory", medicineId,
                    "Added medicine #" + medicineId + " to pharmacy #" + pharmacyId + " qty=" + quantity, true);
            return created;
        }
        existing.updateQuantity(quantity);
        existing.updatePrice(price);
        existing.updateMinimumStock(minimumStock);
        audit.record("INVENTORY_UPDATE", "Inventory", medicineId,
                "Updated medicine #" + medicineId + " at pharmacy #" + pharmacyId
                        + " qty=" + quantity + " price=" + price, true);
        return existing;
    }

    /** Removes a medicine's inventory line from a pharmacy when no active orders reference it. */
    public void removeInventoryItem(int pharmacyId, int medicineId) {
        guard.requireRole(UserRole.ADMIN);
        Pharmacy pharmacy = getPharmacyById(pharmacyId);
        if (hasActiveOrderReferencingMedicine(pharmacyId, medicineId)) {
            audit.record("INVENTORY_REMOVE_FAILED", "Inventory", medicineId,
                    "Blocked removal while active orders exist at pharmacy #" + pharmacyId, false);
            throw new ValidationException("Cannot remove medicine #" + medicineId
                    + " from inventory while active orders reference it.");
        }
        if (!pharmacy.removeInventoryItem(medicineId)) {
            throw new MedicineNotFoundException("Medicine " + medicineId + " is not stocked by "
                    + pharmacy.getName() + ".");
        }
        audit.record("INVENTORY_REMOVE", "Inventory", medicineId,
                "Removed medicine #" + medicineId + " from pharmacy #" + pharmacyId, true);
    }

    private int getActiveUnpaidDemand(int pharmacyId, int medicineId) {
        int sum = 0;
        for (Order o : db.getOrders().values()) {
            if (o.getPharmacyId() == pharmacyId
                    && (o.getStatus() == OrderStatus.PENDING || o.getStatus() == OrderStatus.CONFIRMED)) {
                for (OrderItem line : o.getOrderItems()) {
                    if (line.getMedicineId() == medicineId) {
                        sum += line.getQuantity();
                    }
                }
            }
        }
        return sum;
    }

    private boolean hasActiveOrderReferencingMedicine(int pharmacyId, int medicineId) {
        for (Order o : db.getOrders().values()) {
            if (o.getPharmacyId() == pharmacyId
                    && (o.getStatus() == OrderStatus.PENDING
                            || o.getStatus() == OrderStatus.CONFIRMED
                            || o.getStatus() == OrderStatus.PROCESSING)) {
                for (OrderItem line : o.getOrderItems()) {
                    if (line.getMedicineId() == medicineId) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public List<InventoryItem> getLowStockItems(int pharmacyId) {
        guard.requireRole(UserRole.ADMIN);
        List<InventoryItem> result = new ArrayList<>();
        for (InventoryItem item : getPharmacyById(pharmacyId).getInventory()) {
            if (item.isLowStock()) {
                result.add(item);
            }
        }
        return result;
    }

    private Patient requirePatient(int patientId) {
        User user = db.getUsers().get(patientId);
        if (!(user instanceof Patient) || !user.isActive()) {
            throw new UserNotFoundException("Patient not found with id: " + patientId);
        }
        return (Patient) user;
    }

    /**
     * Creates a PENDING order. Prices are copied from the inventory. Stock is verified but not reserved
     * or deducted.
     *
     * @param quantities medicine id mapped to the requested quantity
     */
    public Order createOrder(int patientId, int pharmacyId, Map<Integer, Integer> quantities) {
        User caller = guard.requireRole(UserRole.PATIENT, UserRole.ADMIN);
        if (caller != null && caller.getRole() == UserRole.PATIENT && caller.getId() != patientId) {
            throw new UnauthorizedException("Patients can only create orders for themselves.");
        }
        requirePatient(patientId);
        Pharmacy pharmacy = getPharmacyById(pharmacyId);
        if (!pharmacy.isActive()) {
            throw new ValidationException("Cannot place orders at an inactive pharmacy.");
        }
        if (quantities == null || quantities.isEmpty()) {
            throw new ValidationException("An order needs at least one medicine.");
        }
        Order order = new Order(db.getIdGenerator().nextId("order"), patientId, pharmacyId,
                LocalDateTime.now(clock));
        for (Map.Entry<Integer, Integer> entry : quantities.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null) {
                throw new ValidationException("Medicine id and quantity are required.");
            }
            int medicineId = entry.getKey();
            int quantity = InputValidator.requirePositive("Quantity", entry.getValue());
            InventoryItem stock = requireStockForOrder(pharmacy, medicineId, quantity);
            order.addItem(new OrderItem(medicineId, quantity, stock.getPrice()));
        }
        db.getOrders().put(order.getOrderId(), order);
        return order;
    }

    private InventoryItem requireStockForOrder(Pharmacy pharmacy, int medicineId, int requestedQuantity) {
        if (!db.getMedicines().containsKey(medicineId)) {
            throw new MedicineNotFoundException(medicineId);
        }
        InventoryItem stock = pharmacy.searchMedicine(medicineId).orElseThrow(() ->
                new MedicineNotFoundException("Medicine " + medicineId + " is not stocked by "
                        + pharmacy.getName() + "."));
        if (requestedQuantity > stock.getQuantity()) {
            throw new InsufficientStockException(medicineId, requestedQuantity, stock.getQuantity());
        }
        return stock;
    }

    /** Safely adds (or increases) an item on a PENDING order after checking ownership and stock. */
    public Order addOrderItem(int orderId, int medicineId, int quantity) {
        Order order = getOrderById(orderId);
        if (order.getStatus() != OrderStatus.PENDING) {
            throw new ValidationException("Items can only be changed while the order is PENDING.");
        }
        InputValidator.requirePositive("Quantity", quantity);
        int existingQty = order.getOrderItems().stream()
                .filter(i -> i.getMedicineId() == medicineId)
                .mapToInt(OrderItem::getQuantity)
                .sum();
        Pharmacy pharmacy = getPharmacyById(order.getPharmacyId());
        InventoryItem stock = requireStockForOrder(pharmacy, medicineId, existingQty + quantity);
        order.addItem(new OrderItem(medicineId, quantity, stock.getPrice()));
        return order;
    }

    /** Updates the quantity of an existing item on a PENDING order after verifying stock. */
    public Order updateOrderItemQuantity(int orderId, int medicineId, int newQuantity) {
        Order order = getOrderById(orderId);
        if (order.getStatus() != OrderStatus.PENDING) {
            throw new ValidationException("Items can only be changed while the order is PENDING.");
        }
        InputValidator.requirePositive("Quantity", newQuantity);
        Pharmacy pharmacy = getPharmacyById(order.getPharmacyId());
        requireStockForOrder(pharmacy, medicineId, newQuantity);
        if (!order.updateItemQuantity(medicineId, newQuantity)) {
            throw new MedicineNotFoundException("Medicine " + medicineId + " is not part of order " + orderId + ".");
        }
        return order;
    }

    /** Removes an item from a PENDING order. */
    public Order removeOrderItem(int orderId, int medicineId) {
        Order order = getOrderById(orderId);
        if (!order.removeItem(medicineId)) {
            throw new MedicineNotFoundException("Medicine " + medicineId + " is not part of order " + orderId + ".");
        }
        return order;
    }

    public Order getOrderById(int orderId) {
        guard.requireAuthenticated();
        Order order = db.getOrders().get(orderId);
        if (order == null) {
            throw new ValidationException("Order not found with id: " + orderId);
        }
        guard.requireOrderOwnerOrAdmin(order);
        return order;
    }

    public BigDecimal calculateOrderTotal(Order order) {
        guard.requireOrderOwnerOrAdmin(order);
        return order.calculateTotal();
    }

    public List<Order> getPatientOrders(int patientId) {
        guard.requireSelfOrRoles(patientId, UserRole.ADMIN);
        List<Order> result = new ArrayList<>();
        for (Order o : db.getOrders().values()) {
            if (o.getPatientId() == patientId) {
                result.add(o);
            }
        }
        return result;
    }

    public List<Order> getAllOrders() {
        guard.requireRole(UserRole.ADMIN);
        return new ArrayList<>(db.getOrders().values());
    }

    /** Verifies that the pharmacy is active and every line of the order can still be served from stock. */
    private void verifyStock(Order order) {
        Pharmacy pharmacy = getPharmacyById(order.getPharmacyId());
        if (!pharmacy.isActive()) {
            throw new ValidationException("Cannot confirm or pay an order for an inactive pharmacy.");
        }
        for (OrderItem line : order.getOrderItems()) {
            InventoryItem stock = pharmacy.searchMedicine(line.getMedicineId()).orElseThrow(() ->
                    new MedicineNotFoundException("Medicine " + line.getMedicineId() + " is no longer stocked."));
            if (line.getQuantity() > stock.getQuantity()) {
                throw new InsufficientStockException(line.getMedicineId(), line.getQuantity(), stock.getQuantity());
            }
        }
    }

    /** PENDING -> CONFIRMED (stock is checked again; nothing is deducted yet). */
    public Order confirmOrder(int orderId) {
        Order order = getOrderById(orderId);
        if (order.getStatus() != OrderStatus.PENDING) {
            throw new ValidationException("Only a PENDING order can be confirmed (current: " + order.getStatus() + ").");
        }
        verifyStock(order);
        order.confirmOrder();
        audit.record("ORDER_CONFIRM", "Order", orderId, "Confirmed order #" + orderId, true);
        return order;
    }

    /** Cancels a PENDING or CONFIRMED order. No stock was deducted so nothing has to be restored. */
    public Order cancelOrder(int orderId) {
        Order order = getOrderById(orderId);
        order.cancelOrder();
        audit.record("ORDER_CANCEL", "Order", orderId, "Cancelled order #" + orderId, true);
        return order;
    }

    /**
     * Pays a CONFIRMED order. If the payment fails nothing changes. If it succeeds the stock of every
     * line is deducted and the order moves to PROCESSING.
     */
    public PaymentResult processPayment(int orderId, PaymentStrategy strategy) {
        if (strategy == null) {
            throw new ValidationException("A payment method is required.");
        }
        synchronized (db) {
            Order order = getOrderById(orderId);
            if (order.getStatus() != OrderStatus.CONFIRMED) {
                throw new ValidationException("Only a CONFIRMED order can be paid (current: " + order.getStatus() + ").");
            }
            verifyStock(order);
            PaymentResult result = strategy.pay(order.calculateTotal());
            if (!result.isSuccess()) {
                audit.record("ORDER_PAYMENT_FAILED", "Order", orderId,
                        "Payment failed for order #" + orderId + " via " + result.getMethod(), false);
                return result;
            }
            Pharmacy pharmacy = getPharmacyById(order.getPharmacyId());
            for (OrderItem line : order.getOrderItems()) {
                pharmacy.searchMedicine(line.getMedicineId()).orElseThrow(() ->
                        new MedicineNotFoundException(line.getMedicineId())).decreaseQuantity(line.getQuantity());
            }
            order.markPaid(result);
            order.updateStatus(OrderStatus.PROCESSING);
            audit.record("ORDER_PAID", "Order", orderId,
                    "Order #" + orderId + " paid via " + result.getMethod() + " total=" + order.getTotalAmount(), true);
            return result;
        }
    }

    /** PROCESSING -> COMPLETED (the pharmacy handed over the medicines). */
    public Order completeOrder(int orderId) {
        guard.requireRole(UserRole.ADMIN);
        Order order = getOrderById(orderId);
        order.updateStatus(OrderStatus.COMPLETED);
        audit.record("ORDER_COMPLETE", "Order", orderId, "Completed order #" + orderId, true);
        return order;
    }
}
