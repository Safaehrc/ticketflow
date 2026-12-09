package com.ticketflow.ticket.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.Instant;

@Entity
@Table(name = "tickets")
@Data
@AllArgsConstructor
@NoArgsConstructor
public class Ticket {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(name = "booking_reference", nullable = false, unique = true)
    private String bookingReference;
    @Column(name = "owner_subject", length = 255)
    private String ownerSubject;
    private String ticketCode; // Code unique non prédictible requis par le CdC
    private String status;     // VALID, USED, CANCELLED
    private Instant issuedAt;
}