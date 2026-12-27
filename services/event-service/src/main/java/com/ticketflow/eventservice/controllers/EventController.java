package com.ticketflow.eventservice.controllers;

import com.ticketflow.eventservice.dto.*;
import com.ticketflow.eventservice.entities.Category;
import com.ticketflow.eventservice.entities.Venue;
import com.ticketflow.eventservice.repos.CategoryRepo;
import com.ticketflow.eventservice.repos.VenueRepo;
import com.ticketflow.eventservice.service.CapacityService;
import com.ticketflow.eventservice.service.EventCommandService;
import com.ticketflow.eventservice.service.EventQueryService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/events")
public class EventController {

    private final EventQueryService service;
    private final CapacityService capacityService;
    private final EventCommandService commandService;
    private final CategoryRepo categoryRepo;
    private final VenueRepo venueRepo;

    public EventController(EventQueryService service, CapacityService capacityService,
                           EventCommandService commandService, CategoryRepo categoryRepo, VenueRepo venueRepo) {
        this.service = service;
        this.capacityService = capacityService;
        this.commandService = commandService;
        this.categoryRepo = categoryRepo;
        this.venueRepo = venueRepo;
    }

    @GetMapping
    public PageResponse<EventSummary> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.search(q, city, category, from, to, page, size);
    }

    @GetMapping("/{id}")
    public EventDetail get(@PathVariable Long id) {
        return service.get(id);
    }

    @GetMapping("/manage")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public List<ManagedEvent> managedEvents(@AuthenticationPrincipal Jwt jwt, Authentication authentication) {
        return service.managedEvents(jwt.getSubject(), isAdmin(authentication));
    }

    @GetMapping("/{id}/organizer-access")
    @PreAuthorize("hasRole('ORGANIZER')")
    public boolean organizerOwnsEvent(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return service.isOwnedBy(id, jwt.getSubject());
    }

    @GetMapping("/creation-options")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public EventCreationOptions creationOptions() {
        List<EventCreationOptions.CategoryOption> categories = categoryRepo.findAll().stream()
                .sorted(Comparator.comparing(Category::getName))
                .map(category -> new EventCreationOptions.CategoryOption(category.getId(), category.getName()))
                .toList();
        List<EventCreationOptions.VenueOption> venues = venueRepo.findAll().stream()
                .sorted(Comparator.comparing(Venue::getCity).thenComparing(Venue::getName))
                .map(venue -> new EventCreationOptions.VenueOption(
                        venue.getId(), venue.getName(), venue.getCity(), venue.getAddress(), venue.getCapacity()))
                .toList();
        return new EventCreationOptions(categories, venues);
    }

    @PostMapping("/categories")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ResponseEntity<EventCreationOptions.CategoryOption> createCategory(
            @Valid @RequestBody CategoryCreateRequest request) {
        String name = request.name().trim();
        Category category = categoryRepo.findByNameIgnoreCase(name)
                .orElseGet(() -> categoryRepo.save(new Category(name)));
        return ResponseEntity.ok(
                new EventCreationOptions.CategoryOption(category.getId(), category.getName()));
    }

    @PostMapping("/venues")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ResponseEntity<EventCreationOptions.VenueOption> createVenue(
            @Valid @RequestBody VenueCreateRequest request) {
        String name = request.name().trim();
        String city = request.city().trim();
        String address = request.address() == null ? "" : request.address().trim();
        Venue venue = venueRepo.findByNameIgnoreCaseAndCityIgnoreCase(name, city)
                .orElseGet(() -> venueRepo.save(new Venue(name, city, address, request.capacity())));
        return ResponseEntity.ok(new EventCreationOptions.VenueOption(
                venue.getId(), venue.getName(), venue.getCity(), venue.getAddress(), venue.getCapacity()));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ResponseEntity<EventDetail> createEvent(
            @Valid @RequestBody EventRequest request, @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.status(201).body(commandService.create(request, jwt.getSubject()));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ManagedEvent updateEvent(
            @PathVariable Long id,
            @Valid @RequestBody EventUpdateRequest request,
            @AuthenticationPrincipal Jwt jwt,
            Authentication authentication) {
        return commandService.update(id, request, jwt.getSubject(), isAdmin(authentication));
    }

    @PostMapping("/{id}/unpublish")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ManagedEvent unpublishEvent(
            @PathVariable Long id, @AuthenticationPrincipal Jwt jwt, Authentication authentication) {
        return commandService.unpublish(id, jwt.getSubject(), isAdmin(authentication));
    }

    @PostMapping("/{id}/publish")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ManagedEvent publishEvent(
            @PathVariable Long id, @AuthenticationPrincipal Jwt jwt, Authentication authentication) {
        return commandService.publish(id, jwt.getSubject(), isAdmin(authentication));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ManagedEvent cancelEvent(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt,
            Authentication authentication) {
        return commandService.cancel(
                id, jwt.getSubject(), isAdmin(authentication), "Bearer " + jwt.getTokenValue());
    }

    @PostMapping("/{id}/reserve-capacity")
    @PreAuthorize("hasAnyRole('CLIENT', 'ADMIN', 'SERVICE')")
    public CapacityReservationResponse reserveDefaultCapacity(
            @PathVariable Long id,
            @RequestParam(value = "tierId", required = false) Long tierId,
            @RequestParam("quantity") int quantity) {
        return capacityService.reserve(id, tierId, quantity);
    }

    @PostMapping("/{id}/tiers/{tierId}/reserve")
    @PreAuthorize("hasAnyRole('CLIENT', 'ADMIN', 'SERVICE')")
    public CapacityReservationResponse reserveTierCapacity(
            @PathVariable Long id,
            @PathVariable Long tierId,
            @RequestParam("quantity") int quantity) {
        return capacityService.reserve(id, tierId, quantity);
    }

    @PostMapping("/{id}/tiers/{tierId}/release")
    @PreAuthorize("hasAnyRole('CLIENT', 'ADMIN', 'ORGANIZER', 'SERVICE')")
    public ResponseEntity<Void> releaseCapacity(
            @PathVariable Long id,
            @PathVariable Long tierId,
            @RequestParam("quantity") int quantity,
            @AuthenticationPrincipal Jwt jwt,
            Authentication authentication) {
        if (isOrganizer(authentication) && !service.isOwnedBy(id, jwt.getSubject())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found");
        }
        capacityService.release(id, tierId, quantity);
        return ResponseEntity.noContent().build();
    }

    private boolean isAdmin(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN"));
    }

    private boolean isOrganizer(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ORGANIZER"));
    }
}
