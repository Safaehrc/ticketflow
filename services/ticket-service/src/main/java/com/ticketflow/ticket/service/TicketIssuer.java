package com.ticketflow.ticket.service;

import com.ticketflow.ticket.model.Ticket;
import java.util.List;

public interface TicketIssuer {
    List<Ticket> reconcileMyTickets(String ownerSubject);

    void issueTickets(String bookingReference, int quantity, String customerSubject);
}
