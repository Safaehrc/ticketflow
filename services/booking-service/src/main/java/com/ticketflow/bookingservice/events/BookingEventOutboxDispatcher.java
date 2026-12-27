package com.ticketflow.bookingservice.events;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketflow.bookingservice.entities.BookingEventOutbox;
import com.ticketflow.bookingservice.repos.BookingEventOutboxRepo;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class BookingEventOutboxDispatcher {

    private static final Logger log = LoggerFactory.getLogger(BookingEventOutboxDispatcher.class);

    private final BookingEventOutboxRepo outbox;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final String topic;

    public BookingEventOutboxDispatcher(
            BookingEventOutboxRepo outbox,
            KafkaTemplate<String, Object> kafkaTemplate,
            ObjectMapper objectMapper,
            @Value("${ticketflow.kafka.topics.bookings:ticketflow.bookings}") String topic) {
        this.outbox = outbox;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.topic = topic;
    }

    @Scheduled(fixedDelayString = "${ticketflow.outbox.poll-interval:1000}")
    @Transactional
    public void dispatchPendingEvents() {
        for (BookingEventOutbox event : outbox
                .findTop50ByPublishedAtIsNullAndNextAttemptAtBeforeOrderByCreatedAtAsc(Instant.now())) {
            try {
                Map<String, Object> payload = objectMapper.readValue(
                        event.getPayload(), new TypeReference<>() { });
                kafkaTemplate.send(topic, event.getAggregateId(), payload).get(10, TimeUnit.SECONDS);
                event.markPublished(Instant.now());
                outbox.save(event);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                scheduleRetry(event, ex);
                return;
            } catch (Exception ex) {
                scheduleRetry(event, ex);
            }
        }
    }

    private void scheduleRetry(BookingEventOutbox event, Exception exception) {
        long backoffSeconds = Math.min(60L, 1L << Math.min(event.getAttempts(), 6));
        event.scheduleRetry(Instant.now().plusSeconds(backoffSeconds));
        outbox.save(event);
        log.warn("Failed to publish {} for booking {}; retry {} is scheduled in {} seconds",
                event.getEventType(), event.getAggregateId(), event.getAttempts(), backoffSeconds, exception);
    }
}
