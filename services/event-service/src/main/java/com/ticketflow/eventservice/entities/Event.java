package com.ticketflow.eventservice.entities;

import jakarta.persistence.*;
import org.hibernate.annotations.Check;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "events")
@Check(name = "events_status_check", constraints =
        "status in ('DRAFT', 'PUBLISHED', 'CLOSED', 'CANCELLED', 'ARCHIVED')")
public class Event {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, length = 500)
    private String summary;

    @Column(length = 4000)
    private String description;

    @Column(nullable = false)
    private Instant startsAt;

    private Instant endsAt;

    @Column(nullable = false)
    private String organizer;

    @Column(length = 255)
    private String ownerSubject;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EventStatus status;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Venue venue;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Category category;

    @OneToMany(mappedBy = "event", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<TicketTier> ticketTiers = new ArrayList<>();

    protected Event() { }

    public Event(String title, String summary, String description, Instant startsAt,
                 Instant endsAt, String organizer, EventStatus status,
                 Venue venue, Category category) {
        this(title, summary, description, startsAt, endsAt, organizer, null, status, venue, category);
    }

    public Event(String title, String summary, String description, Instant startsAt,
                 Instant endsAt, String organizer, String ownerSubject, EventStatus status,
                 Venue venue, Category category) {
        this.title = title;
        this.summary = summary;
        this.description = description;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.organizer = organizer;
        this.ownerSubject = ownerSubject;
        this.status = status;
        this.venue = venue;
        this.category = category;
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public String getSummary() { return summary; }
    public String getDescription() { return description; }
    public Instant getStartsAt() { return startsAt; }
    public Instant getEndsAt() { return endsAt; }
    public String getOrganizer() { return organizer; }
    public String getOwnerSubject() { return ownerSubject; }
    public EventStatus getStatus() { return status; }
    public Venue getVenue() { return venue; }
    public Category getCategory() { return category; }
    public List<TicketTier> getTicketTiers() { return ticketTiers; }

    public void addTicketTier(TicketTier tier) {
        this.ticketTiers.add(tier);
    }

    public void updateDetails(String title, String summary, String description, Instant startsAt,
                              Instant endsAt, String organizer) {
        this.title = title;
        this.summary = summary;
        this.description = description;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.organizer = organizer;
    }

    public void setStatus(EventStatus status) {
        this.status = status;
    }
}