package com.ticketflow.ticket.controller;

import com.ticketflow.ticket.dto.PageResponse;
import com.ticketflow.ticket.dto.TicketValidationResponse;
import com.ticketflow.ticket.model.Ticket;
import com.ticketflow.ticket.repository.TicketRepository;
import com.ticketflow.ticket.service.TicketIssuer;
import com.ticketflow.ticket.service.TicketValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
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
    private final TicketIssuer ticketIssuer;
    private final TicketValidator ticketValidator;

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PageResponse<Ticket>> getAllTickets(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 50);
        String normalizedQuery = q == null || q.isBlank() ? null : q.trim();
        String normalizedStatus = status == null || status.isBlank() ? null : status.trim().toUpperCase();
        Page<Ticket> result = ticketRepository.search(normalizedQuery, normalizedStatus,
                PageRequest.of(safePage, safeSize));
        return ResponseEntity.ok(new PageResponse<>(result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages()));
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<List<Ticket>> getMyTickets(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(ticketRepository.findAllByOwnerSubjectOrderByIssuedAtDescTicketNumberAsc(
                jwt.getSubject()));
    }

    @PostMapping("/me/reconcile")
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<List<Ticket>> reconcileMyTickets(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(ticketIssuer.reconcileMyTickets(jwt.getSubject()));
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
                ? ticketRepository.findFirstByBookingReferenceOrderByTicketNumber(bookingReference)
                : ticketRepository.findFirstByBookingReferenceAndOwnerSubjectOrderByTicketNumber(
                        bookingReference, jwt.getSubject()))
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/{ticketCode}/validate")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ResponseEntity<TicketValidationResponse> validateTicket(@PathVariable String ticketCode) {
        return ResponseEntity.ok(ticketValidator.validate(ticketCode));
    }
}