package com.ticketflow.payment.controller;

import com.ticketflow.payment.service.PaymentSimulator;
import com.ticketflow.payment.dto.PaymentSimulationResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentSimulator paymentSimulator;

    @PostMapping("/{bookingReference}/simulate")
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<PaymentSimulationResponse> simulatePayment(@PathVariable String bookingReference) {
        return ResponseEntity.ok(paymentSimulator.simulatePayment(bookingReference));
    }
}