package com.ticketflow.ticket.controller;

import com.ticketflow.ticket.model.Ticket;
import com.ticketflow.ticket.repository.TicketRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/tickets")
@RequiredArgsConstructor
public class TicketController {

    private final TicketRepository ticketRepository;

    @GetMapping
    public ResponseEntity<List<Ticket>> getAllTickets() {
        return ResponseEntity.ok(ticketRepository.findAll());
    }

    @GetMapping("/booking/{bookingReference}")
    public ResponseEntity<Ticket> getTicketByBookingReference(@PathVariable String bookingReference) {
        return ticketRepository.findByBookingReference(bookingReference)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
}