package com.pharmaguide360.pharmacy;

import com.pharmaguide360.utilities.InputValidator;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * One line of an order: a medicine, a quantity and the unit price at the time of ordering.
 */
public class OrderItem implements Serializable {
    private static final long serialVersionUID = 1L;

    private final int medicineId;
    private int quantity;
    private final BigDecimal unitPrice;

    public OrderItem(int medicineId, int quantity, BigDecimal unitPrice) {
        this.medicineId = InputValidator.requirePositive("Medicine id", medicineId);
        this.quantity = InputValidator.requirePositive("Quantity", quantity);
        this.unitPrice = InputValidator.requireMoney("Unit price", unitPrice);
    }

    public int getMedicineId() {
        return medicineId;
    }

    public int getQuantity() {
        return quantity;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public BigDecimal calculateSubtotal() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }

    public void updateQuantity(int newQuantity) {
        this.quantity = InputValidator.requirePositive("Quantity", newQuantity);
    }
}
