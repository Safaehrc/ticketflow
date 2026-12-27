package com.ticketflow.eventservice.clients;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "booking-service", url = "${ticketflow.clients.booking-service.url:}")
public interface BookingClient {

    @PostMapping("/api/v1/bookings/events/{eventId}/cancel")
    int cancelForEvent(
            @PathVariable("eventId") Long eventId,
            @RequestHeader("Authorization") String authorization);
}
