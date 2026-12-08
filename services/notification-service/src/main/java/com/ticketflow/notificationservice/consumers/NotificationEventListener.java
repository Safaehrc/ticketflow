package com.ticketflow.notificationservice.consumers;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import lombok.extern.slf4j.Slf4j;

import java.util.Map;

@Slf4j
@Component
public class NotificationEventListener {

    @KafkaListener(topics = "${ticketflow.kafka.topics.bookings}", groupId = "${spring.kafka.consumer.group-id}")
    public void handleBookingEvent(Map<String, Object> eventData) {
        log.info("Événement reçu dans le notification-service : {}", eventData);

        // Exemple d'extraction des données du message JSON converti en Map
        Object bookingReference = eventData.get("bookingReference");
        Object status = eventData.get("status");

        log.info("Traitement de la notification pour la réservation : {} - Statut : {}", bookingReference, status);

        // Logique d'enregistrement en base (H2) ou d'envoi de notification simulée
    }
}