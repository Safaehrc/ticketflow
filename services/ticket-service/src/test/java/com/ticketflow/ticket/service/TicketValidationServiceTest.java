package com.ticketflow.ticket.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

import com.ticketflow.ticket.clients.BookingAccessResponse;
import com.ticketflow.ticket.clients.BookingClient;
import com.ticketflow.ticket.dto.TicketValidationResult;
import com.ticketflow.ticket.model.Ticket;
import com.ticketflow.ticket.repository.TicketRepository;
import feign.FeignException;
import feign.Request;
import feign.Response;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class TicketValidationServiceTest {

    @Mock
    TicketRepository ticketRepository;

    @Mock
    BookingClient bookingClient;

    @InjectMocks
    TicketValidationService service;

    @Test
    void acceptsAConfirmedTicketOnlyOnce() {
        Ticket ticket = ticket("VALID");
        when(ticketRepository.findByTicketCode("TKT-123")).thenReturn(Optional.of(ticket));
        when(bookingClient.getByReference("BK-123"))
                .thenReturn(new BookingAccessResponse("BK-123", "CONFIRMED", 1, "client-subject"));
        when(ticketRepository.markUsedIfValid("ticket-1")).thenReturn(1);

        var result = service.validate("TKT-123");

        assertEquals(TicketValidationResult.VALIDATED, result.result());
        verify(ticketRepository).markUsedIfValid("ticket-1");
    }

    @Test
    void reportsUsedTicketsWithoutAcceptingThemAgain() {
        Ticket ticket = ticket("USED");
        when(ticketRepository.findByTicketCode("TKT-123")).thenReturn(Optional.of(ticket));
        when(bookingClient.getByReference("BK-123"))
                .thenReturn(new BookingAccessResponse("BK-123", "CONFIRMED", 1, "client-subject"));

        var result = service.validate("TKT-123");

        assertEquals(TicketValidationResult.ALREADY_USED, result.result());
        verify(ticketRepository, never()).markUsedIfValid("ticket-1");
    }

    @Test
    void cancelsTicketsWhenTheirBookingWasCancelled() {
        Ticket ticket = ticket("VALID");
        when(ticketRepository.findByTicketCode("TKT-123")).thenReturn(Optional.of(ticket));
        when(bookingClient.getByReference("BK-123"))
                .thenReturn(new BookingAccessResponse("BK-123", "CANCELLED", 1, "client-subject"));
        when(ticketRepository.markCancelledIfValid("ticket-1")).thenReturn(1);

        var result = service.validate("TKT-123");

        assertEquals(TicketValidationResult.CANCELLED, result.result());
        verify(ticketRepository).markCancelledIfValid("ticket-1");
        verify(ticketRepository, never()).markUsedIfValid("ticket-1");
    }

    @Test
    void doesNotAcceptTicketsWhenTheBookingIsNotConfirmed() {
        Ticket ticket = ticket("VALID");
        when(ticketRepository.findByTicketCode("TKT-123")).thenReturn(Optional.of(ticket));
        when(bookingClient.getByReference("BK-123"))
                .thenReturn(new BookingAccessResponse("BK-123", "PENDING_PAYMENT", 1, "client-subject"));

        var result = service.validate("TKT-123");

        assertEquals(TicketValidationResult.BOOKING_NOT_CONFIRMED, result.result());
        verify(ticketRepository, never()).markUsedIfValid("ticket-1");
    }

    @Test
    void hidesTicketsForBookingsTheOrganizerCannotAccess() {
        when(ticketRepository.findByTicketCode("TKT-123")).thenReturn(Optional.of(ticket("VALID")));
        when(bookingClient.getByReference("BK-123")).thenThrow(notFound());

        assertThrows(ResponseStatusException.class, () -> service.validate("TKT-123"));
        verify(ticketRepository, never()).markUsedIfValid("ticket-1");
    }

    private Ticket ticket(String status) {
        Ticket ticket = new Ticket();
        ticket.setId("ticket-1");
        ticket.setBookingReference("BK-123");
        ticket.setTicketCode("TKT-123");
        ticket.setTicketNumber(1);
        ticket.setTicketCount(1);
        ticket.setStatus(status);
        return ticket;
    }

    private FeignException notFound() {
        Request request = Request.create(
                Request.HttpMethod.GET, "/api/v1/bookings/reference/BK-123", Map.of(),
                null, StandardCharsets.UTF_8, null);
        Response response = Response.builder()
                .status(404)
                .request(request)
                .headers(Map.of())
                .build();
        return FeignException.errorStatus("BookingClient#getByReference", response);
    }
}
