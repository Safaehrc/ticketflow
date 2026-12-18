package com.ticketflow.aiassistant.service;

import com.ticketflow.aiassistant.client.McpToolClient;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

public class AssistantPublicMcpTools {

    private static final int MAX_LIMIT = 50;
    private static final int MAX_FILTER_LENGTH = 100;

    private final McpToolClient mcpToolClient;

    public AssistantPublicMcpTools(McpToolClient mcpToolClient) {
        this.mcpToolClient = mcpToolClient;
    }

    @Tool(name = "search_public_events",
            description = "Search published public events by optional text, category, city, and result limit.")
    public Object searchPublicEvents(
            @ToolParam(description = "Optional search text", required = false) String text,
            @ToolParam(description = "Optional event category", required = false) String category,
            @ToolParam(description = "Optional venue city", required = false) String city,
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
        return mcpToolClient.callTool(null, "search_public_events", arguments);
    }

    @Tool(name = "get_public_event",
            description = "Get the details of a published public event by its positive numeric event ID.")
    public Object getPublicEvent(@ToolParam(description = "Positive numeric event ID") Long eventId) {
        if (eventId == null || eventId < 1) {
            throw new IllegalArgumentException("eventId must be positive");
        }
        return mcpToolClient.callTool(null, "get_public_event", Map.of("eventId", eventId));
    }

    private static void putIfPresent(Map<String, Object> arguments, String name, Object value) {
        if (value != null) {
            arguments.put(name, value);
        }
    }

    private static void validateFilter(String value, String name) {
        if (value != null && value.trim().length() > MAX_FILTER_LENGTH) {
            throw new IllegalArgumentException(name + " must be at most " + MAX_FILTER_LENGTH + " characters");
        }
    }
}
