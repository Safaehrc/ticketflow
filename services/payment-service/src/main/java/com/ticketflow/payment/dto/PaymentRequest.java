package com.ticketflow.payment.dto;

import java.math.BigDecimal;

public record PaymentRequest(
        Long bookingId,
        String bookingReference,
        BigDecimal amount,
        String currency,
        String paymentMethod,
        Boolean success
) {
}
