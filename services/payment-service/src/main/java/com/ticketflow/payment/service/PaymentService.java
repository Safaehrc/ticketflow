package com.ticketflow.payment.service;

import com.ticketflow.payment.clients.BookingClient;
import com.ticketflow.payment.clients.BookingPaymentInfo;
import com.ticketflow.payment.event.PaymentSucceededEvent;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final BookingClient bookingClient;
    private static final String TOPIC_PAYMENT_SUCCESS = "payment-succeeded-topic";

    public String simulatePayment(String bookingReference, BigDecimal amount, boolean success) {
        BookingPaymentInfo booking;
        try {
            booking = bookingClient.getByReference(bookingReference);
        } catch (FeignException.NotFound exception) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Booking not found: " + bookingReference, exception);
        }
        if (booking.totalPrice() == null || booking.totalPrice().compareTo(amount) != 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payment amount does not match the booking total");
        }
        if (!"PENDING_PAYMENT".equals(booking.status())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Booking is not awaiting payment");
        }
        String paymentId = UUID.randomUUID().toString();

        if (success) {
            log.info("Paiement réussi simulé pour la réservation : {}", bookingReference);
            PaymentSucceededEvent event = new PaymentSucceededEvent(
                    paymentId, bookingReference, booking.customerSubject(), amount, Instant.now());
            kafkaTemplate.send(TOPIC_PAYMENT_SUCCESS, bookingReference, event);
        } else {
            log.warn("Paiement échoué simulé pour la réservation : {}", bookingReference);
        }

        return paymentId;
    }
}