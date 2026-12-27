package com.ticketflow.bookingservice.controllers;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import com.ticketflow.bookingservice.clients.EventClient;
import com.ticketflow.bookingservice.clients.EventResponse;
import com.ticketflow.bookingservice.clients.CustomerClient;
import com.ticketflow.bookingservice.clients.CustomerResponse;
import com.ticketflow.bookingservice.entities.Booking;
import com.ticketflow.bookingservice.events.BookingEventPublisher;
import com.ticketflow.bookingservice.exceptions.CustomerServiceUnavailableException;
import feign.FeignException;
import feign.Request;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.context.annotation.Import;

@SpringBootTest
@AutoConfigureMockMvc
@Import(com.ticketflow.bookingservice.BookingTestSecurityConfiguration.class)
class BookingControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    EventClient eventClient;

    @MockitoBean
    CustomerClient customerClient;

    @MockitoBean
    BookingEventPublisher eventPublisher;

    private static Request fakeRequest() {
        return Request.create(Request.HttpMethod.GET, "/api/v1/events/1",
                Map.of(), null, StandardCharsets.UTF_8, null);
    }

    private static String body(long eventId, int quantity) {
        return "{\"eventId\":" + eventId + ",\"quantity\":" + quantity + "}";
    }

    @Test
    void createsBookingWhenEventExists() throws Exception {
        when(customerClient.getCurrentCustomer(anyString())).thenReturn(new CustomerResponse(1L));
        when(eventClient.getById(1L))
                .thenReturn(new EventResponse(1L, "Soirée Jazz", Instant.now()));

        mockMvc.perform(post("/api/v1/bookings")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(1, 2)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.status").value("PENDING_PAYMENT"))
                .andExpect(jsonPath("$.eventTitle").value("Soirée Jazz"));

        verify(customerClient).getCurrentCustomer("Bearer token");
        verify(eventPublisher).publishCreated(any(Booking.class));
    }

    @Test
    void returns404WhenEventDoesNotExist() throws Exception {
        when(customerClient.getCurrentCustomer(anyString())).thenReturn(new CustomerResponse(1L));
        when(eventClient.getById(anyLong()))
                .thenThrow(new FeignException.NotFound("not found", fakeRequest(), null, null));

        mockMvc.perform(post("/api/v1/bookings")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(999, 1)))
                .andExpect(status().isNotFound());
    }

    @Test
    void returns503WhenEventServiceIsDown() throws Exception {
        when(customerClient.getCurrentCustomer(anyString())).thenReturn(new CustomerResponse(1L));
        when(eventClient.getById(anyLong()))
                .thenThrow(new FeignException.ServiceUnavailable("down", fakeRequest(), null, null));

        mockMvc.perform(post("/api/v1/bookings")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(1, 1)))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void returns503WhenCustomerServiceIsDown() throws Exception {
        when(customerClient.getCurrentCustomer(anyString()))
                .thenThrow(new CustomerServiceUnavailableException(new IllegalStateException("connection refused")));

        mockMvc.perform(post("/api/v1/bookings")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(1, 1)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value("Customer service is currently unavailable"));
    }

    @Test
    void rejectsInvalidQuantity() throws Exception {
        when(customerClient.getCurrentCustomer(anyString())).thenReturn(new CustomerResponse(1L));
        mockMvc.perform(post("/api/v1/bookings")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(1, 0)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void idempotentBookingReturnsSameBooking() throws Exception {
        when(customerClient.getCurrentCustomer(anyString())).thenReturn(new CustomerResponse(1L));
        when(eventClient.getById(1L))
                .thenReturn(new EventResponse(1L, "Soirée Jazz", Instant.now()));

        String idemBody = "{\"eventId\":1,\"quantity\":2,\"idempotencyKey\":\"idem-key-123\"}";

        // First call
        String resp1 = mockMvc.perform(post("/api/v1/bookings")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(idemBody))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        // Second call with same idempotency key
        mockMvc.perform(post("/api/v1/bookings")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(idemBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.idempotencyKey").value("idem-key-123"));
    }

    @Test
    void returns409WhenCapacityExceeded() throws Exception {
        when(customerClient.getCurrentCustomer(anyString())).thenReturn(new CustomerResponse(1L));
        when(eventClient.getById(1L))
                .thenReturn(new EventResponse(1L, "Soirée Jazz", Instant.now()));
        when(eventClient.reserveCapacity(anyLong(), anyLong(), anyInt()))
                .thenThrow(new FeignException.Conflict("Capacity exceeded", fakeRequest(), null, null));

        mockMvc.perform(post("/api/v1/bookings")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventId\":1,\"quantity\":5,\"ticketTierId\":1}"))
                .andExpect(status().isConflict());
    }

    @Test
    void returns503WhenCapacityReservationFails() throws Exception {
        when(customerClient.getCurrentCustomer(anyString())).thenReturn(new CustomerResponse(1L));
        when(eventClient.getById(1L))
                .thenReturn(new EventResponse(1L, "Soirée Jazz", Instant.now()));
        when(eventClient.reserveCapacity(anyLong(), anyLong(), anyInt()))
                .thenThrow(new FeignException.ServiceUnavailable("down", fakeRequest(), null, null));

        mockMvc.perform(post("/api/v1/bookings")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventId\":1,\"quantity\":2,\"ticketTierId\":1}"))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void listsCustomerBookings() throws Exception {
        mockMvc.perform(get("/api/v1/bookings/me")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT"))))
                .andExpect(status().isOk());
    }

    @Test
    void listsAllBookingsForAdminOnly() throws Exception {
        mockMvc.perform(get("/api/v1/bookings/admin")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                        .andExpect(jsonPath("$.content").isArray())
                        .andExpect(jsonPath("$.page").value(0))
                        .andExpect(jsonPath("$.size").value(20));

        mockMvc.perform(get("/api/v1/bookings/admin")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ORGANIZER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void organizerCanReadOnlyBookingsForOwnedEvents() throws Exception {
        when(customerClient.getCurrentCustomer(anyString())).thenReturn(new CustomerResponse(1L));
        when(eventClient.getById(1L))
                .thenReturn(new EventResponse(1L, "Soirée Jazz", Instant.now()));
        when(eventClient.isOwnedByCurrentOrganizer(anyLong(), anyString())).thenReturn(true, false);

        String location = mockMvc.perform(post("/api/v1/bookings")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(1, 2)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getHeader("Location");

        mockMvc.perform(get(location)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ORGANIZER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventTitle").value("Soirée Jazz"));

        mockMvc.perform(get(location)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ORGANIZER"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void organizerCanCancelBookingsOnlyForOwnedEvents() throws Exception {
        Long eventId = 91L;
        when(customerClient.getCurrentCustomer(anyString())).thenReturn(new CustomerResponse(1L));
        when(eventClient.getById(eventId))
                .thenReturn(new EventResponse(eventId, "Soirée Jazz", Instant.now()));
        when(eventClient.isOwnedByCurrentOrganizer(eq(eventId), anyString())).thenReturn(true, false);

        mockMvc.perform(post("/api/v1/bookings")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(eventId, 2)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/bookings/events/{eventId}/cancel", eventId)
                        .with(jwt().jwt(token -> token.tokenValue("organizer-access-token"))
                                .authorities(new SimpleGrantedAuthority("ROLE_ORGANIZER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(1));
        verify(eventClient).isOwnedByCurrentOrganizer(eq(eventId), org.mockito.ArgumentMatchers.argThat(value -> value.startsWith("Bearer ")));

        mockMvc.perform(post("/api/v1/bookings/events/{eventId}/cancel", eventId)
                        .with(jwt().jwt(token -> token.tokenValue("organizer-access-token"))
                                .authorities(new SimpleGrantedAuthority("ROLE_ORGANIZER"))))
                .andExpect(status().isNotFound());

        verify(eventPublisher).publishCancelled(any(Booking.class));
    }

    @Test
    void cancellingEventRefundsConfirmedBookingsAndPublishesRefundEvent() throws Exception {
        Long eventId = 92L;
        when(customerClient.getCurrentCustomer(anyString())).thenReturn(new CustomerResponse(1L));
        when(eventClient.getById(eventId))
                .thenReturn(new EventResponse(eventId, "Soirée annulée", Instant.now()));
        when(eventClient.isOwnedByCurrentOrganizer(eq(eventId), anyString())).thenReturn(true);

        String location = mockMvc.perform(post("/api/v1/bookings")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(eventId, 2)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getHeader("Location");
        mockMvc.perform(post(location + "/confirm")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        mockMvc.perform(post("/api/v1/bookings/events/{eventId}/cancel", eventId)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ORGANIZER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(1));

        verify(eventPublisher).publishRefunded(org.mockito.ArgumentMatchers.argThat(
                booking -> booking.getStatus().name().equals("REFUNDED")));
    }

    @Test
    void customerCannotReadAnotherCustomersBooking() throws Exception {
        String ownerSubject = UUID.randomUUID().toString();
        String otherSubject = UUID.randomUUID().toString();
        when(customerClient.getCurrentCustomer(anyString())).thenReturn(new CustomerResponse(1L));
        when(eventClient.getById(1L))
                .thenReturn(new EventResponse(1L, "Soirée Jazz", Instant.now()));

        String location = mockMvc.perform(post("/api/v1/bookings")
                        .with(jwt().jwt(token -> token.subject(ownerSubject))
                                .authorities(new SimpleGrantedAuthority("ROLE_CLIENT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(1, 2)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getHeader("Location");

        mockMvc.perform(get(location)
                        .with(jwt().jwt(token -> token.subject(otherSubject))
                                .authorities(new SimpleGrantedAuthority("ROLE_CLIENT"))))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/bookings/me")
                        .with(jwt().jwt(token -> token.subject(otherSubject))
                                .authorities(new SimpleGrantedAuthority("ROLE_CLIENT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        mockMvc.perform(get(location)
                        .with(jwt().jwt(token -> token.subject(ownerSubject))
                                .authorities(new SimpleGrantedAuthority("ROLE_CLIENT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerSubject").value(ownerSubject));
    }
}