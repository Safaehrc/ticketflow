package com.ticketflow.mcptoolserver.tools;

import com.ticketflow.mcptoolserver.client.BookingServiceClient;
import com.ticketflow.mcptoolserver.client.BookingServiceClient.BookingDetails;
import com.ticketflow.mcptoolserver.client.EventServiceClient;
import com.ticketflow.mcptoolserver.client.EventServiceClient.EventDetails;
import com.ticketflow.mcptoolserver.client.EventServiceClient.EventPage;
import com.ticketflow.mcptoolserver.client.EventServiceClient.EventSummary;
import com.ticketflow.mcptoolserver.client.EventServiceClient.TicketTier;
import com.ticketflow.mcptoolserver.client.EventServiceClient.Venue;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

@Component
public class TicketFlowTools {

    private static final int DEFAULT_LIMIT = 20;
    private static final int MAX_LIMIT = 50;
    private static final int MAX_FILTER_LENGTH = 100;

    private final EventServiceClient eventService;
    private final BookingServiceClient bookingService;

    public TicketFlowTools(EventServiceClient eventService, BookingServiceClient bookingService) {
        this.eventService = eventService;
        this.bookingService = bookingService;
    }

    @McpTool(description = "Search published public events by optional text, category, or city.")
    public PublicEventSearch search_public_events(
            @McpToolParam(description = "Optional text to match against the event title.", required = false)
            String text,
            @McpToolParam(description = "Optional event category.", required = false)
            String category,
            @McpToolParam(description = "Optional venue city.", required = false)
            String city,
            @McpToolParam(description = "Maximum results to return, from 1 to 50.", required = false)
            Integer limit) {
        int boundedLimit = limit == null ? DEFAULT_LIMIT : limit;
        validateLimit(boundedLimit);
        String safeText = validateFilter(text, "text");
        String safeCategory = validateFilter(category, "category");
        String safeCity = validateFilter(city, "city");

        EventPage page = eventService.search(safeText, safeCategory, safeCity, boundedLimit);
        List<PublicEventSummary> events = page.content().stream()
                .map(TicketFlowTools::toPublicSummary)
                .toList();
        return new PublicEventSearch(events, page.totalElements(), page.totalPages());
    }

    @McpTool(description = "Get public details of a published event. Draft events are not returned.")
    public PublicEvent get_public_event(
            @McpToolParam(description = "The public event identifier.") Long eventId) {
        if (eventId == null || eventId < 1) {
            throw new IllegalArgumentException("eventId must be a positive number");
        }
        EventDetails event = eventService.getPublishedEvent(eventId);
        return toPublicEvent(event);
    }

    @McpTool(description = "List bookings belonging to the authenticated user.")
    public List<PublicBooking> get_my_bookings() {
        JwtAuthenticationToken caller = currentCaller();
        return bookingService.getMyBookings(bearerToken(caller)).stream()
                .map(TicketFlowTools::toPublicBooking)
                .toList();
    }

    @McpTool(description = "Get the status of one of the authenticated user's bookings.")
    public PublicBooking get_booking_status(
            @McpToolParam(description = "The booking identifier.") Long bookingId) {
        if (bookingId == null || bookingId < 1) {
            throw new IllegalArgumentException("bookingId must be a positive number");
        }
        JwtAuthenticationToken caller = currentCaller();
        BookingDetails booking = bookingService.getBooking(bookingId, bearerToken(caller));
        if (!caller.getToken().getSubject().equals(booking.customerSubject())) {
            throw new AccessDeniedException("The booking does not belong to the authenticated user");
        }
        return toPublicBooking(booking);
    }

    private static JwtAuthenticationToken currentCaller() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)
                || !authentication.isAuthenticated()
                || jwtAuthentication.getToken().getSubject() == null
                || jwtAuthentication.getToken().getSubject().isBlank()) {
            throw new AccessDeniedException("An authenticated user token is required");
        }
        return jwtAuthentication;
    }

    private static String bearerToken(JwtAuthenticationToken caller) {
        return "Bearer " + caller.getToken().getTokenValue();
    }

    private static String validateFilter(String value, String name) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > MAX_FILTER_LENGTH) {
            throw new IllegalArgumentException(name + " must be at most " + MAX_FILTER_LENGTH + " characters");
        }
        return trimmed;
    }

    private static void validateLimit(int limit) {
        if (limit < 1 || limit > MAX_LIMIT) {
            throw new IllegalArgumentException("limit must be between 1 and " + MAX_LIMIT);
        }
    }

    private static PublicEventSummary toPublicSummary(EventSummary event) {
        return new PublicEventSummary(event.id(), event.title(), event.summary(), event.startsAt(),
                event.city(), event.venueName(), event.category(), event.startingPrice(), event.available());
    }

    private static PublicEvent toPublicEvent(EventDetails event) {
        Venue venue = event.venue();
        List<PublicTicketTier> tiers = event.ticketTiers().stream()
                .map(TicketFlowTools::toPublicTier)
                .toList();
        return new PublicEvent(event.id(), event.title(), event.summary(), event.description(),
                event.startsAt(), event.endsAt(), event.organizer(),
                new PublicVenue(venue.name(), venue.city(), venue.address()),
                event.category(), tiers);
    }

    private static PublicTicketTier toPublicTier(TicketTier tier) {
        return new PublicTicketTier(tier.name(), tier.price(), tier.availableCapacity());
    }

    private static PublicBooking toPublicBooking(BookingDetails booking) {
        return new PublicBooking(booking.id(), booking.bookingReference(), booking.eventId(),
                booking.eventTitle(), booking.tierName(), booking.quantity(),
                booking.totalPrice(), booking.status(), booking.createdAt(), booking.expiresAt());
    }

    public record PublicEventSearch(List<PublicEventSummary> events, long totalResults, int totalPages) { }

    public record PublicEventSummary(Long id, String title, String summary, Instant startsAt,
                                     String city, String venueName, String category,
                                     BigDecimal startingPrice, boolean available) { }

    public record PublicEvent(Long id, String title, String summary, String description,
                              Instant startsAt, Instant endsAt, String organizer,
                              PublicVenue venue, String category, List<PublicTicketTier> ticketTiers) { }

    public record PublicVenue(String name, String city, String address) { }

    public record PublicTicketTier(String name, BigDecimal price, int availableCapacity) { }

    public record PublicBooking(Long id, String bookingReference, Long eventId, String eventTitle,
                                String tierName, int quantity, BigDecimal totalPrice,
                                String status, Instant createdAt, Instant expiresAt) { }
}
