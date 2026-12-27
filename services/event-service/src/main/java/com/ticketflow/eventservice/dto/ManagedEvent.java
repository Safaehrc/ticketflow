package com.ticketflow.eventservice.dto;

import com.ticketflow.eventservice.entities.Event;
import com.ticketflow.eventservice.entities.EventStatus;
import java.time.Instant;

public record ManagedEvent(
        Long id,
        String title,
        String summary,
        String description,
        Instant startsAt,
        Instant endsAt,
        String organizer,
        String city,
        EventStatus status) {

    public static ManagedEvent from(Event event) {
        return new ManagedEvent(
                event.getId(),
                event.getTitle(),
                event.getSummary(),
                event.getDescription(),
                event.getStartsAt(),
                event.getEndsAt(),
                event.getOrganizer(),
                event.getVenue().getCity(),
                event.getStatus());
    }
}
