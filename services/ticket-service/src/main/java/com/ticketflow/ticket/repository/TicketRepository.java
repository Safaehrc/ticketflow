package com.ticketflow.ticket.repository;

import com.ticketflow.ticket.model.Ticket;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface TicketRepository extends JpaRepository<Ticket, String> {
    Optional<Ticket> findByBookingReference(String bookingReference);
}