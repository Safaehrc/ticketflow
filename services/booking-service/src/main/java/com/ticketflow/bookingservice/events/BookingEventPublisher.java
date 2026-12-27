package com.ticketflow.bookingservice.events;

import com.ticketflow.bookingservice.entities.Booking;
import com.ticketflow.bookingservice.entities.BookingEventOutbox;
import com.ticketflow.bookingservice.repos.BookingEventOutboxRepo;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class BookingEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(BookingEventPublisher.class);

    private final BookingEventOutboxRepo outbox;
    private final ObjectMapper objectMapper;
    private final String topic;

    public BookingEventPublisher(
            BookingEventOutboxRepo outbox,
            ObjectMapper objectMapper,
            @Value("${ticketflow.kafka.topics.bookings:ticketflow.bookings}") String topic) {
        this.outbox = outbox;
        this.objectMapper = objectMapper;
        this.topic = topic;
    }

    public void publishCreated(Booking booking) {
        publish("BookingCreated", booking);
    }

    public void publishConfirmed(Booking booking) {
        publish("BookingConfirmed", booking);
    }

    public void publishExpired(Booking booking) {
        publish("BookingExpired", booking);
    }

    public void publishCancelled(Booking booking) {
        publish("BookingCancelled", booking);
    }

    public void publishRefunded(Booking booking) {
        publish("BookingRefunded", booking);
    }

    private void publish(String eventType, Booking booking) {
        DomainEvent<BookingEventPayload> event = DomainEvent.of(
                eventType,
                booking.getBookingReference(),
                BookingEventPayload.from(booking)
        );
        try {
            outbox.save(new BookingEventOutbox(
                    event.eventId(), eventType, booking.getBookingReference(), objectMapper.writeValueAsString(event)));
            log.info("Queued {} event for booking reference {} on {}",
                    eventType, booking.getBookingReference(), topic);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException(
                    "Could not serialize " + eventType + " for booking " + booking.getBookingReference(), ex);
        }
    }
}
