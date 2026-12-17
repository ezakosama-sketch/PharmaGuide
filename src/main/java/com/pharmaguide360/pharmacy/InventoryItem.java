package com.pharmaguide360.pharmacy;

import com.pharmaguide360.exceptions.InsufficientStockException;
import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.utilities.InputValidator;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * Stock of one medicine in one pharmacy. The quantity can never become negative.
 */
public class InventoryItem implements Serializable {
    private static final long serialVersionUID = 1L;

    private final int inventoryId;
    private final int medicineId;
    private int quantity;
    private BigDecimal price;
    private int minimumStock;

    public InventoryItem(int inventoryId, int medicineId, int quantity, BigDecimal price, int minimumStock) {
        this.inventoryId = inventoryId;
        this.medicineId = InputValidator.requirePositive("Medicine id", medicineId);
        this.quantity = InputValidator.requireNonNegative("Quantity", quantity);
        this.price = positivePrice(price);
        this.minimumStock = InputValidator.requireNonNegative("Minimum stock", minimumStock);
    }

    private static BigDecimal positivePrice(BigDecimal price) {
        BigDecimal value = InputValidator.requireMoney("Price", price);
        if (value.signum() == 0) {
            throw new ValidationException("Price must be greater than zero.");
        }
        return value;
    }

    public int getInventoryId() {
        return inventoryId;
    }

    public int getMedicineId() {
        return medicineId;
    }

    public int getQuantity() {
        return quantity;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public int getMinimumStock() {
        return minimumStock;
    }

    /** Sets the stock to an absolute value (must not be negative). */
    public void updateQuantity(int newQuantity) {
        this.quantity = InputValidator.requireNonNegative("Quantity", newQuantity);
    }

    public void updatePrice(BigDecimal newPrice) {
        this.price = positivePrice(newPrice);
    }

    public void updateMinimumStock(int newMinimum) {
        this.minimumStock = InputValidator.requireNonNegative("Minimum stock", newMinimum);
    }

    /** Adds stock (restocking). */
    public void increaseQuantity(int amount) {
        InputValidator.requirePositive("Amount", amount);
        this.quantity = Math.addExact(this.quantity, amount);
    }

    /** Removes stock; fails without changing anything when not enough is available. */
    public void decreaseQuantity(int amount) {
        InputValidator.requirePositive("Amount", amount);
        if (amount > quantity) {
            throw new InsufficientStockException(medicineId, amount, quantity);
        }
        this.quantity -= amount;
    }

    public boolean isAvailable() {
        return quantity > 0;
    }

    public boolean isLowStock() {
        return quantity <= minimumStock;
    }

    @Override
    public String toString() {
        return "Inventory #" + inventoryId + " | medicine " + medicineId + " | qty " + quantity
                + " | price " + price + (isLowStock() ? " | LOW STOCK" : "");
    }
}
