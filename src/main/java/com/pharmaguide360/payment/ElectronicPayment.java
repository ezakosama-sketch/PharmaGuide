package com.pharmaguide360.payment;

import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.utilities.InputValidator;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

/**
 * Simulated card payment. Only the last four digits are kept. For testing, card numbers that
 * end with "0000" are always declined; every other valid number is approved.
 */
public class ElectronicPayment implements PaymentStrategy {
    private final String cardHolder;
    private final String maskedCardNumber;
    private final boolean declined;

    public ElectronicPayment(String cardHolder, String cardNumber) {
        this.cardHolder = InputValidator.requireNonBlank("Card holder", cardHolder);
        String digits = cardNumber == null ? "" : cardNumber.replaceAll("[\\s-]", "");
        if (!digits.matches("[0-9]{13,19}")) {
            throw new ValidationException("Card number must contain 13 to 19 digits.");
        }
        String last4 = digits.substring(digits.length() - 4);
        this.maskedCardNumber = "**** **** **** " + last4;
        this.declined = "0000".equals(last4);
    }

    @Override
    public PaymentResult pay(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            return PaymentResult.failure(getMethodName(), "Amount to pay must be greater than zero.");
        }
        if (declined) {
            return PaymentResult.failure(getMethodName(), "Card " + maskedCardNumber + " was declined.");
        }
        BigDecimal charged = amount.setScale(2, RoundingMode.HALF_UP);
        String reference = "EP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        return PaymentResult.success(getMethodName(), reference, charged, BigDecimal.ZERO.setScale(2),
                "Card " + maskedCardNumber + " (" + cardHolder + ") approved.");
    }

    @Override
    public String getMethodName() {
        return "ELECTRONIC";
    }
}
