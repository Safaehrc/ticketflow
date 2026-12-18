package com.ticketflow.mcptoolserver.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ticketflow.mcptoolserver.client.BookingServiceClient;
import com.ticketflow.mcptoolserver.client.BookingServiceClient.BookingDetails;
import com.ticketflow.mcptoolserver.client.EventServiceClient;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;

@ExtendWith(MockitoExtension.class)
class TicketFlowToolsTest {

    @Mock
    private EventServiceClient eventService;

    @Mock
    private BookingServiceClient bookingService;

    private TicketFlowTools tools;

    @BeforeEach
    void setUp() {
        tools = new TicketFlowTools(eventService, bookingService);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void searchRejectsLimitsAboveTheConfiguredMaximum() {
        assertThrows(IllegalArgumentException.class,
                () -> tools.search_public_events(null, null, null, 51));
        verifyNoInteractions(eventService);
    }

    @Test
    void myBookingsUsesTheAuthenticatedTokenAndReturnsOnlyPublicFields() {
        authenticateAs("user-123", "user-token");
        when(bookingService.getMyBookings("Bearer user-token")).thenReturn(List.of(
                new BookingDetails(7L, "BK-ABC", 99L, "user-123", 4L,
                        "Public concert", 2L, "Standard", BigDecimal.TEN,
                        BigDecimal.valueOf(20), 2, "CONFIRMED", "private-idempotency-key",
                        Instant.parse("2026-01-01T10:00:00Z"), Instant.parse("2026-01-01T10:15:00Z"))));

        List<TicketFlowTools.PublicBooking> result = tools.get_my_bookings();

        assertEquals(1, result.size());
        assertEquals("BK-ABC", result.getFirst().bookingReference());
        assertEquals("Public concert", result.getFirst().eventTitle());
        assertTrue(List.of(TicketFlowTools.PublicBooking.class.getRecordComponents()).stream()
                .noneMatch(component -> component.getName().equals("customerId")
                        || component.getName().equals("customerSubject")
                        || component.getName().equals("idempotencyKey")));
        verify(bookingService).getMyBookings("Bearer user-token");
    }

    @Test
    void myBookingsRejectsAnAnonymousMcpCaller() {
        assertThrows(AccessDeniedException.class, tools::get_my_bookings);
        verifyNoInteractions(bookingService);
    }

    @Test
    void bookingStatusRejectsARecordOwnedByAnotherSubject() {
        authenticateAs("user-123", "user-token");
        when(bookingService.getBooking(42L, "Bearer user-token")).thenReturn(
                new BookingDetails(42L, "BK-OTHER", 99L, "different-user", 4L,
                        "Public concert", 2L, "Standard", BigDecimal.TEN,
                        BigDecimal.TEN, 1, "CONFIRMED", null,
                        Instant.parse("2026-01-01T10:00:00Z"), null));

        assertThrows(AccessDeniedException.class, () -> tools.get_booking_status(42L));
    }

    private static void authenticateAs(String subject, String tokenValue) {
        Jwt jwt = Jwt.withTokenValue(tokenValue)
                .header("alg", "none")
                .subject(subject)
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of()));
    }
}
