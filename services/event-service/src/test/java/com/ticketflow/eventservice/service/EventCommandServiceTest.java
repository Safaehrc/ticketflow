package com.ticketflow.eventservice.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketflow.eventservice.clients.BookingClient;
import com.ticketflow.eventservice.entities.Category;
import com.ticketflow.eventservice.entities.Event;
import com.ticketflow.eventservice.entities.EventStatus;
import com.ticketflow.eventservice.entities.Venue;
import com.ticketflow.eventservice.repos.CategoryRepo;
import com.ticketflow.eventservice.repos.EventRepo;
import com.ticketflow.eventservice.repos.VenueRepo;
import feign.FeignException;
import feign.Request;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class EventCommandServiceTest {

    @Test
    void retriesTransientBookingCancellationFailure() {
        EventRepo events = mock(EventRepo.class);
        BookingClient bookings = mock(BookingClient.class);
        Event event = new Event("Concert", "Résumé", "", Instant.now(), null, "Organisateur",
                "owner", EventStatus.PUBLISHED, new Venue("Salle", "Rabat", "", 100),
                new Category("Musique"));
        when(events.findWithVenueById(7L)).thenReturn(Optional.of(event));
        when(events.save(event)).thenReturn(event);
        when(bookings.cancelForEvent(eq(7L), anyString()))
                .thenThrow(bookingServiceUnavailable())
                .thenReturn(1);

        EventCommandService service = new EventCommandService(
                events, mock(VenueRepo.class), mock(CategoryRepo.class), bookings);
        var result = service.cancel(7L, "owner", false, "Bearer token");

        assertThat(result.status()).isEqualTo(EventStatus.CANCELLED);
        verify(bookings, times(2)).cancelForEvent(7L, "Bearer token");
    }

    private static FeignException.ServiceUnavailable bookingServiceUnavailable() {
        Request request = Request.create(
                Request.HttpMethod.POST, "/api/v1/bookings/events/7/cancel",
                Map.of(), null, StandardCharsets.UTF_8, null);
        return new FeignException.ServiceUnavailable("booking service unavailable", request, null, null);
    }
}
