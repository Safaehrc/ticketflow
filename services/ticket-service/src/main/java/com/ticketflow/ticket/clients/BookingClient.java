package com.ticketflow.ticket.clients;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import java.util.List;

@FeignClient(name = "booking-service", url = "${ticketflow.clients.booking-service.url:}")
public interface BookingClient {

    @GetMapping("/api/v1/bookings/ticket-access/{reference}")
    BookingAccessResponse getByReference(@PathVariable("reference") String reference);

    @GetMapping("/api/v1/bookings/me")
    List<BookingAccessResponse> getMyBookings();
}
