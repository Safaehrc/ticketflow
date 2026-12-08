package com.ticketflow.payment.controller;

import com.ticketflow.payment.service.PaymentService;
import com.ticketflow.payment.dto.PaymentRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping("/{bookingReference}/simulate")
    @PreAuthorize("hasAnyRole('CLIENT', 'ADMIN')")
    public ResponseEntity<Map<String, Object>> simulatePayment(
            @PathVariable String bookingReference,
            @RequestParam BigDecimal amount,
            @RequestParam(defaultValue = "true") boolean success) {
        return createPaymentResponse(bookingReference, amount, success);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('CLIENT', 'ADMIN')")
    public ResponseEntity<Map<String, Object>> simulatePayment(@RequestBody PaymentRequest request) {
        if (request.bookingReference() == null || request.bookingReference().isBlank() || request.amount() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "bookingReference and amount are required");
        }

        return createPaymentResponse(
                request.bookingReference(),
                request.amount(),
                request.success() == null || request.success());
    }

    private ResponseEntity<Map<String, Object>> createPaymentResponse(
            String bookingReference, BigDecimal amount, boolean success) {
        String paymentId = paymentService.simulatePayment(bookingReference, amount, success);

        return ResponseEntity.ok(Map.of(
                "paymentId", paymentId,
                "bookingReference", bookingReference,
                "status", success ? "PAID" : "FAILED"
        ));
    }
}