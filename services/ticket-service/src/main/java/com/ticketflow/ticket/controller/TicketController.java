package com.ticketflow.ticket.controller;

import com.ticketflow.ticket.model.Ticket;
import com.ticketflow.ticket.repository.TicketRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/tickets")
@RequiredArgsConstructor
public class TicketController {

    private final TicketRepository ticketRepository;

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<Ticket>> getAllTickets() {
        return ResponseEntity.ok(ticketRepository.findAll());
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<List<Ticket>> getMyTickets(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(ticketRepository.findAllByOwnerSubject(jwt.getSubject()));
    }

    @GetMapping("/booking/{bookingReference}")
    @PreAuthorize("hasAnyRole('CLIENT', 'ADMIN')")
    public ResponseEntity<Ticket> getTicketByBookingReference(
            @PathVariable String bookingReference,
            @AuthenticationPrincipal Jwt jwt,
            Authentication authentication) {
        boolean admin = authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN"));
        return (admin
                ? ticketRepository.findByBookingReference(bookingReference)
                : ticketRepository.findByBookingReferenceAndOwnerSubject(bookingReference, jwt.getSubject()))
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
}