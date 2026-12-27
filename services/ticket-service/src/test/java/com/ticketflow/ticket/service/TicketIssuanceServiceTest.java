package com.ticketflow.ticket.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketflow.ticket.clients.BookingAccessResponse;
import com.ticketflow.ticket.clients.BookingClient;
import com.ticketflow.ticket.model.Ticket;
import com.ticketflow.ticket.repository.TicketRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcOperations;

class TicketIssuanceServiceTest {

    @Test
    void createsOneDistinctTicketForEveryPlace() {
        TicketRepository repository = mock(TicketRepository.class);
        BookingClient bookingClient = mock(BookingClient.class);
        JdbcOperations jdbcOperations = mock(JdbcOperations.class);
        when(repository.findAllByBookingReferenceOrderByTicketNumber("BK-123")).thenReturn(List.of());

        new TicketIssuanceService(repository, bookingClient, jdbcOperations)
                .issueTickets("BK-123", 3, "client-subject");

        var tickets = org.mockito.ArgumentCaptor.forClass(Ticket.class);
        verify(repository, times(3)).save(tickets.capture());
        assertEquals(List.of(1, 2, 3), tickets.getAllValues().stream().map(Ticket::getTicketNumber).toList());
        assertEquals(List.of(3, 3, 3), tickets.getAllValues().stream().map(Ticket::getTicketCount).toList());
        assertEquals(List.of("client-subject", "client-subject", "client-subject"),
                tickets.getAllValues().stream().map(Ticket::getOwnerSubject).toList());
        verify(repository).flush();
    }

    @Test
    void fillsMissingIndividualTicketsWithoutDuplicatingExistingOnes() {
        TicketRepository repository = mock(TicketRepository.class);
        JdbcOperations jdbcOperations = mock(JdbcOperations.class);
        Ticket existing = new Ticket();
        existing.setId("legacy-ticket");
        existing.setBookingReference("BK-123");
        existing.setTicketNumber(1);
        existing.setTicketCount(1);
        existing.setOwnerSubject(null);
        when(repository.findAllByBookingReferenceOrderByTicketNumber("BK-123"))
                .thenReturn(List.of(existing));

        new TicketIssuanceService(repository, mock(BookingClient.class), jdbcOperations)
                .issueTickets("BK-123", 3, "client-subject");

        assertEquals(3, existing.getTicketCount());
        assertEquals("client-subject", existing.getOwnerSubject());
        var saved = org.mockito.ArgumentCaptor.forClass(Ticket.class);
        verify(repository, times(3)).save(saved.capture());
        assertEquals(2, saved.getAllValues().stream().filter(ticket -> ticket.getId() == null).count());
        verify(repository).flush();
    }

    @Test
    void reconcilesOnlyConfirmedBookingsAndReturnsTheCustomersTickets() {
        TicketRepository repository = mock(TicketRepository.class);
        BookingClient bookingClient = mock(BookingClient.class);
        JdbcOperations jdbcOperations = mock(JdbcOperations.class);
        when(bookingClient.getMyBookings()).thenReturn(List.of(
                new BookingAccessResponse("BK-123", "CONFIRMED", 2, "client-subject"),
                new BookingAccessResponse("BK-456", "PENDING_PAYMENT", 4, "client-subject")));
        when(repository.findAllByBookingReferenceOrderByTicketNumber("BK-123")).thenReturn(List.of());
        when(repository.findAllByOwnerSubjectOrderByIssuedAtDescTicketNumberAsc("client-subject"))
                .thenReturn(List.of());

        new TicketIssuanceService(repository, bookingClient, jdbcOperations).reconcileMyTickets("client-subject");

        verify(repository, times(2)).save(any(Ticket.class));
        verify(repository, never()).findAllByBookingReferenceOrderByTicketNumber("BK-456");
        verify(repository).findAllByOwnerSubjectOrderByIssuedAtDescTicketNumberAsc("client-subject");
    }
}
