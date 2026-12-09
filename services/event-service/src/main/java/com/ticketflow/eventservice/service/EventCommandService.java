package com.ticketflow.eventservice.service;

import com.ticketflow.eventservice.dto.EventDetail;
import com.ticketflow.eventservice.dto.EventRequest;
import com.ticketflow.eventservice.dto.TicketTierInfo;
import com.ticketflow.eventservice.dto.VenueInfo;
import com.ticketflow.eventservice.entities.Event;
import com.ticketflow.eventservice.entities.EventStatus;
import com.ticketflow.eventservice.entities.TicketTier;
import com.ticketflow.eventservice.repos.CategoryRepo;
import com.ticketflow.eventservice.repos.EventRepo;
import com.ticketflow.eventservice.repos.VenueRepo;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class EventCommandService {

    private final EventRepo events;
    private final VenueRepo venues;
    private final CategoryRepo categories;

    public EventCommandService(EventRepo events, VenueRepo venues, CategoryRepo categories) {
        this.events = events;
        this.venues = venues;
        this.categories = categories;
    }

    @Transactional
    public EventDetail create(EventRequest request) {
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
}
