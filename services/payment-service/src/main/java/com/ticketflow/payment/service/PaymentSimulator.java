package com.ticketflow.payment.service;

import com.ticketflow.payment.dto.PaymentSimulationResponse;

public interface PaymentSimulator {
    PaymentSimulationResponse simulatePayment(String bookingReference);
}
