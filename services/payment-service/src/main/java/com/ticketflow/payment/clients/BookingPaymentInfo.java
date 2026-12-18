package com.ticketflow.payment.clients;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;

@JsonIgnoreProperties(ignoreUnknown = true)
public record BookingPaymentInfo(String customerSubject, BigDecimal totalPrice, String status) {
}
