package com.ticketflow.mcptoolserver.client;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class EventServiceClient {

    private static final ParameterizedTypeReference<EventPage> EVENT_PAGE_TYPE =
            new ParameterizedTypeReference<>() { };

    private final RestClient restClient;

    public EventServiceClient(@Qualifier("eventServiceRestClient") RestClient eventServiceRestClient) {
        this.restClient = eventServiceRestClient;
    }

    public EventPage search(String text, String category, String city, int limit) {
        return restClient.get()
                .uri(uriBuilder -> {
                    var builder = uriBuilder.path("/api/v1/events")
                            .queryParam("page", 0)
                            .queryParam("size", limit);
                    builder.queryParamIfPresent("q", Optional.ofNullable(text));
                    builder.queryParamIfPresent("category", Optional.ofNullable(category));
                    builder.queryParamIfPresent("city", Optional.ofNullable(city));
                    return builder.build();
                })
                .retrieve()
                .body(EVENT_PAGE_TYPE);
    }

    public EventDetails getPublishedEvent(long eventId) {
        return restClient.get()
                .uri("/api/v1/events/{id}", eventId)
                .retrieve()
                .body(EventDetails.class);
    }

    public record EventPage(List<EventSummary> content, Integer number, int size,
                            long totalElements, int totalPages) { }

    public record EventSummary(Long id, String title, String summary, Instant startsAt,
                               String city, String venueName, String category,
                               BigDecimal startingPrice, boolean available) { }

    public record EventDetails(Long id, String title, String summary, String description,
                               Instant startsAt, Instant endsAt, String organizer,
                               Venue venue, String category, List<TicketTier> ticketTiers) { }

    public record Venue(String name, String city, String address) { }

    public record TicketTier(String name, BigDecimal price, int availableCapacity) { }
}
