package com.ticketflow.bookingservice.controllers;

import com.ticketflow.bookingservice.dto.BookingRequest;
import com.ticketflow.bookingservice.dto.BookingResponse;
import com.ticketflow.bookingservice.entities.Booking;
import com.ticketflow.bookingservice.clients.CustomerClient;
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

@RestController
@RequestMapping("/api/v1/bookings")
public class BookingController {

    private final BookingService service;
    private final CustomerClient customerClient;

    public BookingController(BookingService service, CustomerClient customerClient) {
        this.service = service;
        this.customerClient = customerClient;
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
        return BookingResponse.from(service.getById(id, jwt.getSubject(), isPrivileged(authentication)));
    }

    @GetMapping("/reference/{reference}")
    @PreAuthorize("hasAnyRole('CLIENT', 'ORGANIZER', 'ADMIN')")
    public BookingResponse getByReference(@PathVariable String reference, @AuthenticationPrincipal Jwt jwt,
                                          Authentication authentication) {
        return BookingResponse.from(service.getByReference(
                reference, jwt.getSubject(), isPrivileged(authentication)));
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('CLIENT')")
    public List<BookingResponse> getMyBookings(@AuthenticationPrincipal Jwt jwt) {
        return service.getByCustomerSubject(jwt.getSubject()).stream().map(BookingResponse::from).toList();
    }

    @PostMapping("/{id}/confirm")
    @PreAuthorize("hasAnyRole('CLIENT', 'ADMIN')")
    public BookingResponse confirm(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt,
                                   Authentication authentication) {
        return BookingResponse.from(service.confirm(id, jwt.getSubject(), isPrivileged(authentication)));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('CLIENT', 'ADMIN')")
    public BookingResponse cancel(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt,
            Authentication authentication) {
        return BookingResponse.from(service.cancel(id, jwt.getSubject(), isPrivileged(authentication)));
    }

    private boolean isPrivileged(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN")
                        || authority.getAuthority().equals("ROLE_ORGANIZER"));
    }
}