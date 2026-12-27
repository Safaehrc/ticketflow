package com.ticketflow.ticket.listener;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.ticketflow.ticket.repository.TicketRepository;
import com.ticketflow.ticket.service.TicketIssuer;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TicketEventListenerTest {

    @Test
    void issuesOneTicketForEachConfirmedPlace() {
        TicketRepository repository = mock(TicketRepository.class);
        TicketIssuer ticketIssuer = mock(TicketIssuer.class);

        new TicketEventListener(repository, ticketIssuer).handleBookingEvent(Map.of(
                "eventType", "BookingConfirmed",
                "aggregateId", "BK-123",
                "payload", Map.of(
                        "bookingReference", "BK-123",
                        "customerSubject", "client-subject",
                        "quantity", 3)));

        verify(ticketIssuer).issueTickets("BK-123", 3, "client-subject");
    }

    @Test
    void cancelsEveryValidTicketWhenItsBookingIsCancelled() {
        TicketRepository repository = mock(TicketRepository.class);

        new TicketEventListener(repository, mock(TicketIssuer.class)).handleBookingEvent(Map.of(
                "eventType", "BookingCancelled",
                "aggregateId", "BK-123"));

        verify(repository).cancelAllValidByBookingReference("BK-123");
    }

    @Test
    void cancelsEveryValidTicketWhenItsBookingIsRefunded() {
        TicketRepository repository = mock(TicketRepository.class);

        new TicketEventListener(repository, mock(TicketIssuer.class)).handleBookingEvent(Map.of(
                "eventType", "BookingRefunded",
                "aggregateId", "BK-123"));

        verify(repository).cancelAllValidByBookingReference("BK-123");
    }
}
