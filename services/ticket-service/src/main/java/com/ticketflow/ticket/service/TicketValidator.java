package com.ticketflow.ticket.service;

import com.ticketflow.ticket.dto.TicketValidationResponse;

public interface TicketValidator {
    TicketValidationResponse validate(String ticketCode);
}
