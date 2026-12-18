package com.ticketflow.aiassistant.controller;

import com.ticketflow.aiassistant.client.McpToolClient;
import com.ticketflow.aiassistant.client.McpToolCallException;
import com.ticketflow.aiassistant.client.McpToolUnavailableException;
import com.ticketflow.aiassistant.service.AssistantChatService;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/assistant")
public class AssistantController {

    private static final int MAX_LIMIT = 50;
    private static final int MAX_FILTER_LENGTH = 100;

    private final McpToolClient mcpToolClient;
    private final AssistantChatService assistantChatService;

    public AssistantController(McpToolClient mcpToolClient, AssistantChatService assistantChatService) {
        this.mcpToolClient = mcpToolClient;
        this.assistantChatService = assistantChatService;
    }

    @PostMapping("/chat")
    public ChatResponse chat(
            @RequestBody ChatRequest request,
            @AuthenticationPrincipal Jwt caller) {
        if (request == null || request.message() == null || request.message().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "message must not be blank");
        }
        try {
            String answer = assistantChatService.chat(request.message(), caller.getTokenValue());
            return new ChatResponse(answer);
        } catch (McpToolCallException exception) {
            throw responseStatusForToolError(exception);
        }
    }

    @GetMapping("/events")
    public Object searchPublicEvents(
            @RequestParam(required = false) String text,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) Integer limit,
            @AuthenticationPrincipal Jwt caller) {
        validateSearchFilters(text, "text");
        validateSearchFilters(category, "category");
        validateSearchFilters(city, "city");
        if (limit != null && (limit < 1 || limit > MAX_LIMIT)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "limit must be between 1 and " + MAX_LIMIT);
        }
        Map<String, Object> arguments = new LinkedHashMap<>();
        putIfPresent(arguments, "text", text);
        putIfPresent(arguments, "category", category);
        putIfPresent(arguments, "city", city);
        putIfPresent(arguments, "limit", limit);
        return callTool(caller, "search_public_events", arguments);
    }

    @GetMapping("/events/{eventId}")
    public Object getPublicEvent(
            @PathVariable Long eventId,
            @AuthenticationPrincipal Jwt caller) {
        requirePositiveId(eventId, "eventId");
        return callTool(caller, "get_public_event", Map.of("eventId", eventId));
    }

    @GetMapping("/bookings/me")
    public Object getMyBookings(@AuthenticationPrincipal Jwt caller) {
        return callTool(caller, "get_my_bookings", Map.of());
    }

    @GetMapping("/bookings/{bookingId}/status")
    public Object getBookingStatus(
            @PathVariable Long bookingId,
            @AuthenticationPrincipal Jwt caller) {
        requirePositiveId(bookingId, "bookingId");
        return callTool(caller, "get_booking_status", Map.of("bookingId", bookingId));
    }

    private Object callTool(Jwt caller, String toolName, Map<String, Object> arguments) {
        try {
            return mcpToolClient.callTool(caller.getTokenValue(), toolName, arguments);
        } catch (McpToolCallException exception) {
            throw responseStatusForToolError(exception);
        }
    }

    private static ResponseStatusException responseStatusForToolError(
            McpToolCallException exception) {
        HttpStatus status = statusForToolError(exception);
        String message = switch (status) {
            case FORBIDDEN -> "You are not allowed to access this resource";
            case NOT_FOUND -> "Requested resource not found";
            case SERVICE_UNAVAILABLE ->
                "MCP tool server (mcp-tool-server) is currently unavailable. "
                        + "Unable to retrieve the requested data.";
            default -> "MCP tool call failed";
        };
        return new ResponseStatusException(status, message);
    }

    private static HttpStatus statusForToolError(McpToolCallException exception) {
        if (exception instanceof McpToolUnavailableException) {
            return HttpStatus.SERVICE_UNAVAILABLE;
        }
        String message = exception.getMessage().toLowerCase(Locale.ROOT);
        String compactMessage = message.replaceAll("\\s+", "");
        if (message.contains("accessdeniedexception")
                || message.contains("does not belong to the authenticated user")
                || message.contains("authenticated user token is required")
                || message.contains("access denied")
                || compactMessage.contains("\"status\":403")
                || message.contains("403 forbidden")) {
            return HttpStatus.FORBIDDEN;
        }

        boolean recognizedResourceTool = "get_public_event".equals(exception.toolName())
                || "get_booking_status".equals(exception.toolName());
        if (recognizedResourceTool
                && (message.contains("not found")
                || compactMessage.contains("\"status\":404")
                || message.contains("404 not found"))) {
            return HttpStatus.NOT_FOUND;
        }
        return HttpStatus.BAD_GATEWAY;
    }

    private static void putIfPresent(Map<String, Object> arguments, String name, Object value) {
        if (value != null) {
            arguments.put(name, value);
        }
    }

    private static void requirePositiveId(Long id, String name) {
        if (id == null || id < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, name + " must be positive");
        }
    }

    private static void validateSearchFilters(String value, String name) {
        if (value != null && value.trim().length() > MAX_FILTER_LENGTH) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    name + " must be at most " + MAX_FILTER_LENGTH + " characters");
        }
    }
}
