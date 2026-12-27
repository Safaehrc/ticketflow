package com.ticketflow.ticket.dto;

public record TicketValidationResponse(
        String ticketCode,
        TicketValidationResult result,
        String message) {
}
