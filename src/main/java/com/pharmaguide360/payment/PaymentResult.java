package com.pharmaguide360.payment;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * Outcome of a simulated payment attempt.
 */
public final class PaymentResult implements Serializable {
    private static final long serialVersionUID = 1L;

    private final boolean success;
    private final String method;
    private final String message;
    private final String reference;
    private final BigDecimal amountCharged;
    private final BigDecimal change;

    private PaymentResult(boolean success, String method, String message, String reference,
                          BigDecimal amountCharged, BigDecimal change) {
        this.success = success;
        this.method = method;
        this.message = message;
        this.reference = reference;
        this.amountCharged = amountCharged;
        this.change = change;
    }

    public static PaymentResult success(String method, String reference, BigDecimal amountCharged,
                                        BigDecimal change, String message) {
        return new PaymentResult(true, method, message, reference, amountCharged, change);
    }

    public static PaymentResult failure(String method, String message) {
        return new PaymentResult(false, method, message, "", BigDecimal.ZERO.setScale(2), BigDecimal.ZERO.setScale(2));
    }

    public boolean isSuccess() {
        return success;
    }

    public String getMethod() {
        return method;
    }

    public String getMessage() {
        return message;
    }

    public String getReference() {
        return reference;
    }

    public BigDecimal getAmountCharged() {
        return amountCharged;
    }

    public BigDecimal getChange() {
        return change;
    }

    @Override
    public String toString() {
        return (success ? "PAYMENT SUCCESSFUL" : "PAYMENT FAILED") + " [" + method + "] " + message
                + (success ? " | ref " + reference + " | charged " + amountCharged : "");
    }
}
