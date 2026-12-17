package com.pharmaguide360.payment;

import java.math.BigDecimal;

/**
 * Strategy interface of the payment module (Strategy design pattern).
 * Every implementation only SIMULATES a payment; no real bank or payment service is contacted.
 */
public interface PaymentStrategy {

    /** Tries to pay the given amount and describes the outcome. */
    PaymentResult pay(BigDecimal amount);

    /** Human readable name of the payment method. */
    String getMethodName();
}
