package com.ticketflow.aiassistant.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ticketflow.aiassistant.client.McpToolClient;
import com.ticketflow.aiassistant.client.McpToolCallException;
import com.ticketflow.aiassistant.client.McpToolUnavailableException;
import com.ticketflow.aiassistant.service.AssistantChatService;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class AssistantControllerTest {

    private static final String TOKEN = "caller-token";
    private static final Object TOOL_RESULT = Map.of("result", "ok");

    @Mock
    private McpToolClient mcpToolClient;

    @Mock
    private AssistantChatService assistantChatService;

    private AssistantController controller;
    private Jwt caller;

    @BeforeEach
    void setUp() {
        controller = new AssistantController(mcpToolClient, assistantChatService);
        caller = Jwt.withTokenValue(TOKEN)
                .header("alg", "none")
                .claim("sub", "caller-subject")
                .build();
    }

    @Test
    void chatPassesUserMessageAndCallerTokenToChatService() {
        when(assistantChatService.chat("Quels événements à Paris ?", TOKEN))
                .thenReturn("Voici les événements à Paris.");

        ChatResponse response = controller.chat(
                new ChatRequest("Quels événements à Paris ?"), caller);

        verify(assistantChatService).chat("Quels événements à Paris ?", TOKEN);
        assertEquals("Voici les événements à Paris.", response.answer());
    }

    @Test
    void rejectsBlankChatMessage() {
        assertThrows(ResponseStatusException.class,
                () -> controller.chat(new ChatRequest("  "), caller));
        verifyNoInteractions(assistantChatService);
    }

    @Test
    void reportsMcpServerUnavailableForChat() {
        when(assistantChatService.chat("Mes réservations", TOKEN))
                .thenThrow(new McpToolUnavailableException("get_my_bookings",
                        new IllegalStateException("connection refused")));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> controller.chat(new ChatRequest("Mes réservations"), caller));

        assertEquals(503, exception.getStatusCode().value());
        assertEquals("MCP tool server (mcp-tool-server) is currently unavailable. "
                + "Unable to retrieve the requested data.", exception.getReason());
    }

    @Test
    void searchPublicEventsPassesFiltersAndCallerTokenToMcp() {
        when(mcpToolClient.callTool(eq(TOKEN), eq("search_public_events"), anyMap()))
                .thenReturn(TOOL_RESULT);

        Object result = controller.searchPublicEvents(" jazz ", null, "Paris", 10, caller);

        verify(mcpToolClient).callTool(TOKEN, "search_public_events",
                Map.of("text", " jazz ", "city", "Paris", "limit", 10));
        assertEquals(TOOL_RESULT, result);
    }

    @Test
    void getPublicEventPassesEventIdAndCallerTokenToMcp() {
        when(mcpToolClient.callTool(eq(TOKEN), eq("get_public_event"), anyMap()))
                .thenReturn(TOOL_RESULT);

        controller.getPublicEvent(7L, caller);

        verify(mcpToolClient).callTool(TOKEN, "get_public_event", Map.of("eventId", 7L));
    }

    @Test
    void bookingStatusPassesBookingIdAndCallerTokenToMcp() {
        when(mcpToolClient.callTool(eq(TOKEN), eq("get_booking_status"), anyMap()))
                .thenReturn(TOOL_RESULT);

        controller.getBookingStatus(42L, caller);

        verify(mcpToolClient).callTool(TOKEN, "get_booking_status", Map.of("bookingId", 42L));
    }

    @Test
    void bookingListCallsMyBookingsToolForCaller() {
        when(mcpToolClient.callTool(eq(TOKEN), eq("get_my_bookings"), anyMap()))
                .thenReturn(TOOL_RESULT);

        controller.getMyBookings(caller);

        verify(mcpToolClient).callTool(TOKEN, "get_my_bookings", Map.of());
    }

    @Test
    void rejectsNonPositiveEventIdBeforeCallingMcp() {
        assertThrows(ResponseStatusException.class, () -> controller.getPublicEvent(0L, caller));
        verifyNoInteractions(mcpToolClient);
    }

    @Test
    void rejectsOutOfRangeSearchLimitBeforeCallingMcp() {
        assertThrows(ResponseStatusException.class,
                () -> controller.searchPublicEvents(null, null, null, 51, caller));
        verifyNoInteractions(mcpToolClient);
    }

    @Test
    void mapsBookingOwnershipErrorsToForbidden() {
        when(mcpToolClient.callTool(eq(TOKEN), eq("get_booking_status"), anyMap()))
                .thenThrow(new McpToolCallException("get_booking_status",
                        "AccessDeniedException: The booking does not belong to the authenticated user"));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> controller.getBookingStatus(42L, caller));

        assertEquals(403, exception.getStatusCode().value());
    }

    @Test
    void mapsMissingBookingsToNotFound() {
        when(mcpToolClient.callTool(eq(TOKEN), eq("get_booking_status"), anyMap()))
                .thenThrow(new McpToolCallException("get_booking_status", "Booking not found: 42"));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> controller.getBookingStatus(42L, caller));

        assertEquals(404, exception.getStatusCode().value());
    }

    @Test
    void keepsUnexpectedMcpErrorsAsBadGateway() {
        when(mcpToolClient.callTool(eq(TOKEN), eq("search_public_events"), anyMap()))
                .thenThrow(new McpToolCallException("search_public_events", "Backend unavailable"));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> controller.searchPublicEvents(null, null, null, null, caller));

        assertEquals(502, exception.getStatusCode().value());
    }
}
