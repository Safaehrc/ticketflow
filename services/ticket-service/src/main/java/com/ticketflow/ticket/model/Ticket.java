package com.ticketflow.ticket.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.Instant;

@Entity
@Table(name = "tickets", uniqueConstraints = {
        @UniqueConstraint(name = "uk_tickets_booking_ticket_number",
                columnNames = {"booking_reference", "ticket_number"})
})
@Data
@AllArgsConstructor
@NoArgsConstructor
public class Ticket {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(name = "booking_reference", nullable = false)
    private String bookingReference;
    @Column(name = "owner_subject", length = 255)
    private String ownerSubject;
    @Column(unique = true, nullable = false)
    private String ticketCode;
    @Column(name = "ticket_number", nullable = false)
    private int ticketNumber;
    @Column(name = "ticket_count", nullable = false)
    private int ticketCount;
    private String status;     // VALID, USED, CANCELLED
    private Instant issuedAt;
}