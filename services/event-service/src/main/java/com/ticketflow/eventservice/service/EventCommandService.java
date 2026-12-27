package com.ticketflow.eventservice.service;

import com.ticketflow.eventservice.dto.EventDetail;
import com.ticketflow.eventservice.dto.EventRequest;
import com.ticketflow.eventservice.dto.EventUpdateRequest;
import com.ticketflow.eventservice.dto.ManagedEvent;
import com.ticketflow.eventservice.dto.TicketTierInfo;
import com.ticketflow.eventservice.dto.VenueInfo;
import com.ticketflow.eventservice.clients.BookingClient;
import com.ticketflow.eventservice.entities.Event;
import com.ticketflow.eventservice.entities.EventStatus;
import com.ticketflow.eventservice.entities.TicketTier;
import com.ticketflow.eventservice.repos.CategoryRepo;
import com.ticketflow.eventservice.repos.EventRepo;
import com.ticketflow.eventservice.repos.VenueRepo;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class EventCommandService {

    private static final Logger log = LoggerFactory.getLogger(EventCommandService.class);
    private static final int BOOKING_CANCEL_ATTEMPTS = 3;

    private final EventRepo events;
    private final VenueRepo venues;
    private final CategoryRepo categories;
    private final BookingClient bookings;

    public EventCommandService(
            EventRepo events, VenueRepo venues, CategoryRepo categories, BookingClient bookings) {
        this.events = events;
        this.venues = venues;
        this.categories = categories;
        this.bookings = bookings;
    }

    @Transactional
    public EventDetail create(EventRequest request, String ownerSubject) {
        var venue = venues.findById(request.venueId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Venue " + request.venueId() + " not found"));
        var category = categories.findById(request.categoryId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Category " + request.categoryId() + " not found"));

        Event event = new Event(
                request.title(),
                request.summary(),
                request.description(),
                request.startsAt(),
                request.endsAt(),
                request.organizer(),
                ownerSubject,
                EventStatus.PUBLISHED,
                venue,
                category);
        request.ticketTiers().forEach(tier -> event.addTicketTier(
                new TicketTier(tier.name(), tier.price(), tier.capacity(), event)));
        Event savedEvent = events.save(event);

        return new EventDetail(savedEvent.getId(), savedEvent.getTitle(), savedEvent.getSummary(),
                savedEvent.getDescription(), savedEvent.getStartsAt(), savedEvent.getEndsAt(),
                savedEvent.getOrganizer(),
                new VenueInfo(venue.getName(), venue.getCity(), venue.getAddress(), venue.getCapacity()),
                category.getName(),
                savedEvent.getTicketTiers().stream()
                        .map(tier -> new TicketTierInfo(tier.getId(), tier.getName(), tier.getPrice(),
                                tier.getCapacity(), tier.getAvailableCapacity()))
                        .toList());
    }

    @Transactional
    public ManagedEvent update(
            Long id, EventUpdateRequest request, String ownerSubject, boolean admin) {
        Event event = requireManagedEvent(id, ownerSubject, admin);
        if (event.getStatus() != EventStatus.PUBLISHED && event.getStatus() != EventStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This event can no longer be edited");
        }
        if (request.endsAt() != null && !request.endsAt().isAfter(request.startsAt())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Event end must be after its start");
        }

        event.updateDetails(request.title(), request.summary(), request.description(),
                request.startsAt(), request.endsAt(), request.organizer());
        return ManagedEvent.from(events.save(event));
    }

    @Transactional
    public ManagedEvent unpublish(Long id, String ownerSubject, boolean admin) {
        Event event = requireManagedEvent(id, ownerSubject, admin);
        if (event.getStatus() == EventStatus.PUBLISHED) {
            event.setStatus(EventStatus.DRAFT);
        } else if (event.getStatus() != EventStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This event cannot be unpublished");
        }
        return ManagedEvent.from(events.save(event));
    }

    @Transactional
    public ManagedEvent publish(Long id, String ownerSubject, boolean admin) {
        Event event = requireManagedEvent(id, ownerSubject, admin);
        if (event.getStatus() != EventStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only draft events can be published");
        }
        event.setStatus(EventStatus.PUBLISHED);
        return ManagedEvent.from(events.save(event));
    }

    public ManagedEvent cancel(
            Long id, String ownerSubject, boolean admin, String authorization) {
        Event event = requireManagedEvent(id, ownerSubject, admin);
        if (event.getStatus() != EventStatus.CANCELLED) {
            event.setStatus(EventStatus.CANCELLED);
            events.save(event);
        }

        cancelBookingsWithRetry(id, authorization);
        return ManagedEvent.from(events.findWithVenueById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found")));
    }

    private void cancelBookingsWithRetry(Long eventId, String authorization) {
        for (int attempt = 1; ; attempt++) {
            try {
                bookings.cancelForEvent(eventId, authorization);
                return;
            } catch (FeignException ex) {
                if (!isTransient(ex) || attempt >= BOOKING_CANCEL_ATTEMPTS) {
                    throw ex;
                }
                log.warn("Booking cancellation failed for event {} (attempt {}/{}); retrying",
                        eventId, attempt, BOOKING_CANCEL_ATTEMPTS, ex);
                try {
                    Thread.sleep(200L * attempt);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(
                            "Interrupted while retrying booking cancellation for event " + eventId, interrupted);
                }
            }
        }
    }

    private boolean isTransient(FeignException exception) {
        int status = exception.status();
        return status < 0 || status == 429 || status >= 500;
    }

    private Event requireManagedEvent(Long id, String ownerSubject, boolean admin) {
        Event event = events.findWithVenueById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
        if (!admin && (ownerSubject == null || !ownerSubject.equals(event.getOwnerSubject()))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found");
        }
        return event;
    }
}
