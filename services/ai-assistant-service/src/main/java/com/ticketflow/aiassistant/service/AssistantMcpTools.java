package com.ticketflow.aiassistant.service;

import com.ticketflow.aiassistant.client.McpToolCallException;
import com.ticketflow.aiassistant.client.McpToolClient;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

public class AssistantMcpTools {

    private static final int MAX_LIMIT = 50;
    private static final int MAX_FILTER_LENGTH = 100;

    private final McpToolClient mcpToolClient;
    private final String bearerToken;
    private final AtomicReference<RuntimeException> mcpFailure = new AtomicReference<>();

    public AssistantMcpTools(McpToolClient mcpToolClient, String bearerToken) {
        this.mcpToolClient = mcpToolClient;
        this.bearerToken = bearerToken;
    }

    @Tool(name = "search_public_events",
            description = "Search published public events by optional text, category, city, and result limit.")
    public Object searchPublicEvents(
            @ToolParam(description = "Optional search text", required = false) String text,
            @ToolParam(description = "Optional event category", required = false) String category,
            @ToolParam(description = "Optional city", required = false) String city,
            @ToolParam(description = "Optional result limit from 1 to 50", required = false) Integer limit) {
        validateFilter(text, "text");
        validateFilter(category, "category");
        validateFilter(city, "city");
        if (limit != null && (limit < 1 || limit > MAX_LIMIT)) {
            throw new IllegalArgumentException("limit must be between 1 and " + MAX_LIMIT);
        }

        Map<String, Object> arguments = new LinkedHashMap<>();
        putIfPresent(arguments, "text", text);
        putIfPresent(arguments, "category", category);
        putIfPresent(arguments, "city", city);
        putIfPresent(arguments, "limit", limit);
        return callTool("search_public_events", arguments);
    }

    @Tool(name = "get_public_event",
            description = "Get the details of a published public event by its positive numeric event ID.")
    public Object getPublicEvent(
            @ToolParam(description = "Positive numeric event ID") Long eventId) {
        requirePositiveId(eventId, "eventId");
        return callTool("get_public_event", Map.of("eventId", eventId));
    }

    @Tool(name = "get_my_bookings",
            description = "List all bookings and reservations (réservations) belonging to the currently authenticated user. Always call this tool when the user asks about their bookings or reservations.")
    public Object getMyBookings() {
        return callTool("get_my_bookings", Map.of());
    }

    @Tool(name = "get_booking_status",
            description = "Get the status of a booking owned by the currently authenticated user, using its positive numeric booking ID.")
    public Object getBookingStatus(
            @ToolParam(description = "Positive numeric booking ID") Long bookingId) {
        requirePositiveId(bookingId, "bookingId");
        return callTool("get_booking_status", Map.of("bookingId", bookingId));
    }

    private Object callTool(String toolName, Map<String, Object> arguments) {
        try {
            return mcpToolClient.callTool(bearerToken, toolName, arguments);
        } catch (McpToolCallException exception) {
            mcpFailure.compareAndSet(null, exception);
            throw exception;
        }
    }

    public void throwIfMcpCallFailed() {
        RuntimeException failure = mcpFailure.get();
        if (failure != null) {
            throw failure;
        }
    }

    private static void putIfPresent(Map<String, Object> arguments, String name, Object value) {
        if (value != null) {
            arguments.put(name, value);
        }
    }

    private static void requirePositiveId(Long id, String name) {
        if (id == null || id < 1) {
            throw new IllegalArgumentException(name + " must be positive");
        }
    }

    private static void validateFilter(String value, String name) {
        if (value != null && value.trim().length() > MAX_FILTER_LENGTH) {
            throw new IllegalArgumentException(name + " must be at most "
                    + MAX_FILTER_LENGTH + " characters");
        }
    }
}
