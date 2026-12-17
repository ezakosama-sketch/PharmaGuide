package com.pharmaguide360.pharmacy;

import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.payment.PaymentResult;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * An order of one patient at one pharmacy. Status changes are validated against a transition table:
 * PENDING -> CONFIRMED -> PROCESSING -> COMPLETED, and PENDING/CONFIRMED -> CANCELLED.
 */
public class Order implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final Map<OrderStatus, Set<OrderStatus>> TRANSITIONS = new EnumMap<>(OrderStatus.class);

    static {
        TRANSITIONS.put(OrderStatus.PENDING, EnumSet.of(OrderStatus.CONFIRMED, OrderStatus.CANCELLED));
        TRANSITIONS.put(OrderStatus.CONFIRMED, EnumSet.of(OrderStatus.PROCESSING, OrderStatus.CANCELLED));
        TRANSITIONS.put(OrderStatus.PROCESSING, EnumSet.of(OrderStatus.COMPLETED));
        TRANSITIONS.put(OrderStatus.COMPLETED, EnumSet.noneOf(OrderStatus.class));
        TRANSITIONS.put(OrderStatus.CANCELLED, EnumSet.noneOf(OrderStatus.class));
    }

    private final int orderId;
    private final int patientId;
    private final int pharmacyId;
    private final List<OrderItem> orderItems = new ArrayList<>();
    private final LocalDateTime orderDate;
    private BigDecimal totalAmount = BigDecimal.ZERO.setScale(2);
    private OrderStatus status = OrderStatus.PENDING;
    private String paymentMethod = "";
    private String paymentReference = "";

    public Order(int orderId, int patientId, int pharmacyId, LocalDateTime orderDate) {
        if (orderDate == null) {
            throw new ValidationException("Order date is required.");
        }
        this.orderId = orderId;
        this.patientId = patientId;
        this.pharmacyId = pharmacyId;
        this.orderDate = orderDate;
    }

    public int getOrderId() {
        return orderId;
    }

    public int getPatientId() {
        return patientId;
    }

    public int getPharmacyId() {
        return pharmacyId;
    }

    public List<OrderItem> getOrderItems() {
        return Collections.unmodifiableList(orderItems);
    }

    public LocalDateTime getOrderDate() {
        return orderDate;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public String getPaymentReference() {
        return paymentReference;
    }

    private void requirePending(String action) {
        if (status != OrderStatus.PENDING) {
            throw new ValidationException("Items can only be changed while the order is PENDING (cannot "
                    + action + " in status " + status + ").");
        }
    }

    /** Adds a line (quantities of the same medicine are merged) and recalculates the total. */
    public void addItem(OrderItem item) {
        requirePending("add items");
        if (item == null) {
            throw new ValidationException("Order item is required.");
        }
        for (OrderItem existing : orderItems) {
            if (existing.getMedicineId() == item.getMedicineId()) {
                existing.updateQuantity(existing.getQuantity() + item.getQuantity());
                calculateTotal();
                return;
            }
        }
        orderItems.add(item);
        calculateTotal();
    }

    public boolean removeItem(int medicineId) {
        requirePending("remove items");
        boolean removed = orderItems.removeIf(i -> i.getMedicineId() == medicineId);
        calculateTotal();
        return removed;
    }

    /** Updates the quantity of an existing line while the order is PENDING. */
    public boolean updateItemQuantity(int medicineId, int newQuantity) {
        requirePending("update items");
        for (OrderItem existing : orderItems) {
            if (existing.getMedicineId() == medicineId) {
                existing.updateQuantity(newQuantity);
                calculateTotal();
                return true;
            }
        }
        return false;
    }

    /** Recomputes the total from the lines using BigDecimal arithmetic. */
    public BigDecimal calculateTotal() {
        BigDecimal sum = BigDecimal.ZERO.setScale(2);
        for (OrderItem item : orderItems) {
            sum = sum.add(item.calculateSubtotal());
        }
        this.totalAmount = sum;
        return sum;
    }

    public void confirmOrder() {
        if (orderItems.isEmpty()) {
            throw new ValidationException("An empty order cannot be confirmed.");
        }
        updateStatus(OrderStatus.CONFIRMED);
    }

    public void cancelOrder() {
        updateStatus(OrderStatus.CANCELLED);
    }

    /** Moves to the new status if the transition is allowed. */
    public void updateStatus(OrderStatus newStatus) {
        if (newStatus == null || !TRANSITIONS.get(status).contains(newStatus)) {
            throw new ValidationException("Invalid order status change: " + status + " -> " + newStatus);
        }
        this.status = newStatus;
    }

    /** Stores the details of a successful payment. */
    public void markPaid(PaymentResult result) {
        if (result == null || !result.isSuccess()) {
            throw new ValidationException("Only a successful payment can be recorded.");
        }
        this.paymentMethod = result.getMethod();
        this.paymentReference = result.getReference();
    }

    public boolean isPaid() {
        return !paymentReference.isEmpty();
    }

    public String getOrderDetails() {
        String nl = System.lineSeparator();
        StringBuilder sb = new StringBuilder("Order #" + orderId + " | " + orderDate.withNano(0)
                + " | patient " + patientId + " | pharmacy " + pharmacyId + " | " + status
                + " | total " + totalAmount + (isPaid() ? " | paid by " + paymentMethod : " | unpaid"));
        for (OrderItem item : orderItems) {
            sb.append(nl).append("  - medicine ").append(item.getMedicineId()).append(" x")
                    .append(item.getQuantity()).append(" @ ").append(item.getUnitPrice())
                    .append(" = ").append(item.calculateSubtotal());
        }
        return sb.toString();
    }
}
