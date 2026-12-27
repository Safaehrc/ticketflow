package com.ticketflow.ticket.service;

import com.ticketflow.ticket.clients.BookingAccessResponse;
import com.ticketflow.ticket.clients.BookingClient;
import com.ticketflow.ticket.model.Ticket;
import com.ticketflow.ticket.repository.TicketRepository;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class TicketIssuanceService implements TicketIssuer {

    private final TicketRepository ticketRepository;
    private final BookingClient bookingClient;
    private final JdbcOperations jdbcOperations;

    @Transactional
    @Override
    public List<Ticket> reconcileMyTickets(String ownerSubject) {
        List<BookingAccessResponse> bookings = bookingClient.getMyBookings();
        for (BookingAccessResponse booking : bookings) {
            if ("CONFIRMED".equals(booking.status()) && booking.quantity() > 0) {
                issueTickets(booking.bookingReference(), booking.quantity(), ownerSubject);
            }
        }
        return ticketRepository.findAllByOwnerSubjectOrderByIssuedAtDescTicketNumberAsc(ownerSubject);
    }

    @Transactional
    @Override
    public void issueTickets(String bookingReference, int quantity, String customerSubject) {
        if (quantity < 1) {
            throw new IllegalArgumentException("Ticket quantity must be positive");
        }

        lockBookingIssuance(bookingReference);
        log.info("Reconciling {} tickets for confirmed booking {}", quantity, bookingReference);
        List<Ticket> existingTickets =
                ticketRepository.findAllByBookingReferenceOrderByTicketNumber(bookingReference);
        Set<Integer> existingNumbers = new HashSet<>();
        for (Ticket existing : existingTickets) {
            existing.setTicketCount(quantity);
            if (customerSubject != null) {
                existing.setOwnerSubject(customerSubject);
            }
            existingNumbers.add(existing.getTicketNumber());
            ticketRepository.save(existing);
        }

        for (int ticketNumber = 1; ticketNumber <= quantity; ticketNumber++) {
            if (existingNumbers.contains(ticketNumber)) {
                continue;
            }
            Ticket ticket = new Ticket();
            ticket.setBookingReference(bookingReference);
            ticket.setOwnerSubject(customerSubject);
            ticket.setTicketCode("TKT-" + UUID.randomUUID().toString().replace("-", "").toUpperCase());
            ticket.setTicketNumber(ticketNumber);
            ticket.setTicketCount(quantity);
            ticket.setStatus("VALID");
            ticket.setIssuedAt(Instant.now());
            ticketRepository.save(ticket);
        }
        ticketRepository.flush();
    }

    private void lockBookingIssuance(String bookingReference) {
        jdbcOperations.execute((ConnectionCallback<Void>) connection -> {
            if ("PostgreSQL".equals(connection.getMetaData().getDatabaseProductName())) {
                try (PreparedStatement statement =
                             connection.prepareStatement("SELECT pg_advisory_xact_lock(hashtext(?)::bigint)")) {
                    statement.setString(1, bookingReference);
                    statement.execute();
                }
            }
            return null;
        });
    }
}
