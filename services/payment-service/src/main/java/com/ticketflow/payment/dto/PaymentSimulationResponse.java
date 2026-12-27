package com.ticketflow.payment.dto;

import java.math.BigDecimal;

public record PaymentSimulationResponse(
        String paymentId,
        String bookingReference,
        BigDecimal amount,
        String currency,
        String status,
        String mode) {
}
