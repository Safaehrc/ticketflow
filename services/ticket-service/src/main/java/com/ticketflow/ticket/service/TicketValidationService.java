package com.ticketflow.ticket.service;

import com.ticketflow.ticket.clients.BookingAccessResponse;
import com.ticketflow.ticket.clients.BookingClient;
import com.ticketflow.ticket.dto.TicketValidationResponse;
import com.ticketflow.ticket.dto.TicketValidationResult;
import com.ticketflow.ticket.model.Ticket;
import com.ticketflow.ticket.repository.TicketRepository;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class TicketValidationService implements TicketValidator {

    private final TicketRepository ticketRepository;
    private final BookingClient bookingClient;

    @Override
    public TicketValidationResponse validate(String ticketCode) {
        Ticket ticket = ticketRepository.findByTicketCode(ticketCode)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ticket not found"));

        BookingAccessResponse booking;
        try {
            booking = bookingClient.getByReference(ticket.getBookingReference());
        } catch (FeignException.NotFound exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Ticket not found or inaccessible");
        }

        if ("CANCELLED".equals(booking.status())) {
            if (ticketRepository.markCancelledIfValid(ticket.getId()) == 1) {
                return response(ticketCode, TicketValidationResult.CANCELLED, "Ce billet a été annulé.");
            }
            ticket = ticketRepository.findById(ticket.getId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ticket not found"));
            if ("USED".equals(ticket.getStatus())) {
                return response(ticketCode, TicketValidationResult.ALREADY_USED, "Ce billet a déjà été utilisé.");
            }
            return response(ticketCode, TicketValidationResult.CANCELLED, "Ce billet a été annulé.");
        }
        if (!"CONFIRMED".equals(booking.status())) {
            return response(ticketCode, TicketValidationResult.BOOKING_NOT_CONFIRMED,
                    "La réservation n’est pas confirmée.");
        }

        if ("VALID".equals(ticket.getStatus())) {
            if (ticketRepository.markUsedIfValid(ticket.getId()) == 1) {
                return response(ticketCode, TicketValidationResult.VALIDATED, "Billet accepté.");
            }
            ticket = ticketRepository.findById(ticket.getId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ticket not found"));
        }

        if ("USED".equals(ticket.getStatus())) {
            return response(ticketCode, TicketValidationResult.ALREADY_USED, "Ce billet a déjà été utilisé.");
        }
        if ("CANCELLED".equals(ticket.getStatus())) {
            return response(ticketCode, TicketValidationResult.CANCELLED, "Ce billet a été annulé.");
        }
        return response(ticketCode, TicketValidationResult.INVALID, "Ce billet n’est pas valide.");
    }

    private TicketValidationResponse response(
            String ticketCode,
            TicketValidationResult result,
            String message) {
        return new TicketValidationResponse(ticketCode, result, message);
    }
}
