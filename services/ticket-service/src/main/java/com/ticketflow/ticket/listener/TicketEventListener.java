package com.ticketflow.ticket.listener;

import com.ticketflow.ticket.model.Ticket;
import com.ticketflow.ticket.repository.TicketRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class TicketEventListener {

    private final TicketRepository ticketRepository;

    @KafkaListener(topics = "payment-succeeded-topic", groupId = "ticket-service-group")
    public void handlePaymentSucceeded(Map<String, Object> eventData) {
        String bookingReference = (String) eventData.get("bookingReference");
        log.info("Événement PaymentSucceeded reçu pour la réservation : {}", bookingReference);

        // --- CONTRÔLE D'IDEMPOTENCE (Step 9) ---
        if (ticketRepository.findByBookingReference(bookingReference).isPresent()) {
            log.warn("Doublon détecté : Un billet existe déjà pour la réservation {}. L'événement est ignoré.", bookingReference);
            return;
        }

        Ticket ticket = new Ticket();
        ticket.setBookingReference(bookingReference);
        Object customerSubject = eventData.get("customerSubject");
        ticket.setOwnerSubject(customerSubject == null ? null : customerSubject.toString());
        ticket.setTicketCode("TKT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        ticket.setStatus("VALID");
        ticket.setIssuedAt(Instant.now());

        try {
            ticketRepository.saveAndFlush(ticket);
        } catch (DataIntegrityViolationException exception) {
            if (ticketRepository.findByBookingReference(bookingReference).isEmpty()) {
                throw exception;
            }
            log.warn("Doublon détecté pendant l'enregistrement : un billet existe déjà pour la réservation {}. L'événement est ignoré.", bookingReference);
            return;
        }
        log.info("Billet unique émis avec succès pour la réservation {} avec le code {}", bookingReference, ticket.getTicketCode());
    }
}