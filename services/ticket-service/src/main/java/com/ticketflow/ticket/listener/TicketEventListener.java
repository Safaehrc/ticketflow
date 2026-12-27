package com.ticketflow.ticket.listener;

import com.ticketflow.ticket.model.Ticket;
import com.ticketflow.ticket.repository.TicketRepository;
import com.ticketflow.ticket.service.TicketIssuer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class TicketEventListener {

    private final TicketRepository ticketRepository;
    private final TicketIssuer ticketIssuer;

    @KafkaListener(
            topics = "${ticketflow.kafka.topics.bookings:ticketflow.bookings}",
            groupId = "ticket-service-booking-events")
    public void handleBookingEvent(Map<String, Object> event) {
        Object aggregateId = event.get("aggregateId");
        if (aggregateId == null) {
            log.warn("Booking event has no booking reference");
            return;
        }
        String bookingReference = aggregateId.toString();
        if ("BookingCancelled".equals(event.get("eventType"))
                || "BookingRefunded".equals(event.get("eventType"))) {
            ticketRepository.cancelAllValidByBookingReference(bookingReference);
            return;
        }
        if ("BookingConfirmed".equals(event.get("eventType"))) {
            Object payload = event.get("payload");
            if (!(payload instanceof Map<?, ?> bookingPayload)) {
                log.warn("BookingConfirmed event for {} has no booking payload", bookingReference);
                return;
            }
            Object quantity = bookingPayload.get("quantity");
            if (!(quantity instanceof Number number) || number.intValue() < 1) {
                log.warn("BookingConfirmed event for {} has no valid ticket quantity", bookingReference);
                return;
            }
            ticketIssuer.issueTickets(
                    bookingReference,
                    number.intValue(),
                    bookingPayload.get("customerSubject") == null
                            ? null
                            : bookingPayload.get("customerSubject").toString());
        }
    }
}