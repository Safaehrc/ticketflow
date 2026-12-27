package com.ticketflow.mcptoolserver.client;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class BookingServiceClient {

    private static final ParameterizedTypeReference<List<BookingDetails>> BOOKING_LIST_TYPE =
            new ParameterizedTypeReference<>() { };

    private final RestClient restClient;

    public BookingServiceClient(@Qualifier("bookingServiceRestClient") RestClient bookingServiceRestClient) {
        this.restClient = bookingServiceRestClient;
    }

    public List<BookingDetails> getMyBookings(String bearerToken) {
        return restClient.get()
                .uri("/api/v1/bookings/me")
                .header(HttpHeaders.AUTHORIZATION, bearerToken)
                .retrieve()
                .body(BOOKING_LIST_TYPE);
    }

    public BookingDetails getBooking(long bookingId, String bearerToken) {
        return restClient.get()
                .uri("/api/v1/bookings/{id}", bookingId)
                .header(HttpHeaders.AUTHORIZATION, bearerToken)
                .retrieve()
                .body(BookingDetails.class);
    }

    public record BookingDetails(Long id, String bookingReference, Long customerId,
                                 String customerSubject, Long eventId, String eventTitle,
                                 Long ticketTierId, String tierName, BigDecimal unitPrice,
                                 BigDecimal totalPrice, int quantity, String status,
                                 String idempotencyKey, Instant createdAt, Instant expiresAt) { }
}
