package com.pharmaguide360.payment;

import com.pharmaguide360.exceptions.ValidationException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

/**
 * Simulated cash payment: succeeds when the cash handed over covers the amount; returns the change.
 */
public class CashPayment implements PaymentStrategy {
    private final BigDecimal amountTendered;

    public CashPayment(BigDecimal amountTendered) {
        if (amountTendered == null || amountTendered.signum() < 0) {
            throw new ValidationException("Cash amount must not be negative.");
        }
        this.amountTendered = amountTendered.setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public PaymentResult pay(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            return PaymentResult.failure(getMethodName(), "Amount to pay must be greater than zero.");
        }
        BigDecimal due = amount.setScale(2, RoundingMode.HALF_UP);
        if (amountTendered.compareTo(due) < 0) {
            return PaymentResult.failure(getMethodName(), "Cash handed over (" + amountTendered
                    + ") is less than the amount due (" + due + ").");
        }
        BigDecimal change = amountTendered.subtract(due);
        String reference = "CASH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        return PaymentResult.success(getMethodName(), reference, due, change,
                "Cash received. Change: " + change);
    }

    @Override
    public String getMethodName() {
        return "CASH";
    }
}
