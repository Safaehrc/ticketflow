package com.ticketflow.payment.service;

import com.ticketflow.payment.clients.BookingClient;
import com.ticketflow.payment.clients.BookingPaymentInfo;
import com.ticketflow.payment.dto.PaymentSimulationResponse;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService implements PaymentSimulator {

    private final BookingClient bookingClient;

    @Override
    public PaymentSimulationResponse simulatePayment(String bookingReference) {
        BookingPaymentInfo booking;
        try {
            booking = bookingClient.getByReference(bookingReference);
        } catch (FeignException.NotFound exception) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Booking not found: " + bookingReference, exception);
        }
        if (!"PENDING_PAYMENT".equals(booking.status())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Booking is not awaiting payment");
        }
        if (booking.totalPrice() == null || booking.totalPrice().signum() <= 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Booking has no payable total");
        }

        log.info("Paiement de démonstration accepté pour la réservation : {}", bookingReference);
        return new PaymentSimulationResponse(
                UUID.randomUUID().toString(),
                bookingReference,
                booking.totalPrice(),
                "MAD",
                "SIMULATED",
                "DEMO");
    }
}