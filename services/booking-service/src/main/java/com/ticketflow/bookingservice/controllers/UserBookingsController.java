package com.ticketflow.bookingservice.controllers;

import com.ticketflow.bookingservice.dto.BookingResponse;
import com.ticketflow.bookingservice.service.BookingService;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me/bookings")
public class UserBookingsController {

    private final BookingService service;

    public UserBookingsController(BookingService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasRole('CLIENT')")
    public List<BookingResponse> listMyBookings(@AuthenticationPrincipal Jwt jwt) {
        return service.getByCustomerSubject(jwt.getSubject()).stream().map(BookingResponse::from).toList();
    }
}