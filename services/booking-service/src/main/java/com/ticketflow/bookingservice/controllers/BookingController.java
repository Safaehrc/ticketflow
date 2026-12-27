package com.ticketflow.bookingservice.controllers;

import com.ticketflow.bookingservice.dto.BookingRequest;
import com.ticketflow.bookingservice.dto.BookingResponse;
import com.ticketflow.bookingservice.dto.PageResponse;
import com.ticketflow.bookingservice.entities.Booking;
import com.ticketflow.bookingservice.clients.CustomerClient;
import com.ticketflow.bookingservice.clients.EventClient;
import com.ticketflow.bookingservice.service.BookingService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/bookings")
public class BookingController {

    private final BookingService service;
    private final CustomerClient customerClient;
    private final EventClient eventClient;

    public BookingController(BookingService service, CustomerClient customerClient, EventClient eventClient) {
        this.service = service;
        this.customerClient = customerClient;
        this.eventClient = eventClient;
    }

    @PostMapping
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<BookingResponse> create(
            @Valid @RequestBody BookingRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        Long customerId = customerClient.getCurrentCustomer("Bearer " + jwt.getTokenValue()).id();
        Booking booking = service.create(request, customerId, jwt.getSubject());
        return ResponseEntity.created(URI.create("/api/v1/bookings/" + booking.getId()))
                .body(BookingResponse.from(booking));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('CLIENT', 'ORGANIZER', 'ADMIN')")
    public BookingResponse getById(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt,
                                   Authentication authentication) {
        if (isAdmin(authentication)) {
            return BookingResponse.from(service.getById(id, jwt.getSubject(), true));
        }
        if (isOrganizer(authentication)) {
            return BookingResponse.from(service.getByIdForOrganizer(id, bearerToken(jwt)));
        }
        return BookingResponse.from(service.getById(id, jwt.getSubject(), false));
    }

    @GetMapping("/ticket-access/{reference}")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public BookingResponse getForTicketValidation(@PathVariable String reference) {
        return BookingResponse.from(service.getByReference(reference, null, true));
    }

    @GetMapping("/reference/{reference}")
    @PreAuthorize("hasAnyRole('CLIENT', 'ORGANIZER', 'ADMIN')")
    public BookingResponse getByReference(@PathVariable String reference, @AuthenticationPrincipal Jwt jwt,
                                          Authentication authentication) {
        if (isAdmin(authentication)) {
            return BookingResponse.from(service.getByReference(reference, jwt.getSubject(), true));
        }
        if (isOrganizer(authentication)) {
            return BookingResponse.from(service.getByReferenceForOrganizer(reference, bearerToken(jwt)));
        }
        return BookingResponse.from(service.getByReference(
                reference, jwt.getSubject(), false));
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('CLIENT')")
    public List<BookingResponse> getMyBookings(@AuthenticationPrincipal Jwt jwt) {
        return service.getByCustomerSubject(jwt.getSubject()).stream().map(BookingResponse::from).toList();
    }

    @GetMapping("/admin")
    @PreAuthorize("hasRole('ADMIN')")
    public PageResponse<BookingResponse> getAllBookings(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) com.ticketflow.bookingservice.entities.BookingStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        PageResponse<Booking> result = service.searchAdminBookings(q, status, page, size);
        return result.map(BookingResponse::from);
    }

    @PostMapping("/events/{eventId}/cancel")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public int cancelEventBookings(
            @PathVariable Long eventId,
            @AuthenticationPrincipal Jwt jwt,
            Authentication authentication) {
        if (!isAdmin(authentication)
                && !eventClient.isOwnedByCurrentOrganizer(eventId, bearerToken(jwt))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found");
        }
        return service.cancelAllForEvent(eventId);
    }

    @PostMapping("/{id}/confirm")
    @PreAuthorize("hasAnyRole('CLIENT', 'ADMIN')")
    public BookingResponse confirm(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt,
                                   Authentication authentication) {
        return BookingResponse.from(service.confirm(id, jwt.getSubject(), isAdmin(authentication)));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('CLIENT', 'ADMIN')")
    public BookingResponse cancel(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt,
            Authentication authentication) {
        return BookingResponse.from(service.cancel(id, jwt.getSubject(), isAdmin(authentication)));
    }

    private boolean isAdmin(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN"));
    }

    private boolean isOrganizer(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ORGANIZER"));
    }

    private String bearerToken(Jwt jwt) {
        return "Bearer " + jwt.getTokenValue();
    }
}