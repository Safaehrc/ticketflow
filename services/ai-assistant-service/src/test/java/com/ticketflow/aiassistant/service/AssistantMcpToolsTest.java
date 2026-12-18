package com.ticketflow.aiassistant.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketflow.aiassistant.client.McpToolClient;
import com.ticketflow.aiassistant.client.McpToolUnavailableException;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AssistantMcpToolsTest {

    private static final String TOKEN = "user-jwt";
    private static final Object TOOL_RESULT = Map.of("events", 2);

    @Mock
    private McpToolClient mcpToolClient;

    @Test
    void searchPublicEventsForwardsArgumentsAndUserToken() {
        when(mcpToolClient.callTool(eq(TOKEN), eq("search_public_events"), anyMap()))
                .thenReturn(TOOL_RESULT);
        AssistantMcpTools tools = new AssistantMcpTools(mcpToolClient, TOKEN);

        Object result = tools.searchPublicEvents("jazz", null, "Paris", 5);

        verify(mcpToolClient).callTool(TOKEN, "search_public_events",
                Map.of("text", "jazz", "city", "Paris", "limit", 5));
        assertEquals(TOOL_RESULT, result);
    }

    @Test
    void getMyBookingsForwardsUserToken() {
        when(mcpToolClient.callTool(eq(TOKEN), eq("get_my_bookings"), anyMap()))
                .thenReturn(TOOL_RESULT);
        AssistantMcpTools tools = new AssistantMcpTools(mcpToolClient, TOKEN);

        Object result = tools.getMyBookings();

        verify(mcpToolClient).callTool(TOKEN, "get_my_bookings", Map.of());
        assertEquals(TOOL_RESULT, result);
    }

    @Test
    void preservesMcpUnavailableFailureForChatService() {
        McpToolUnavailableException unavailable =
                new McpToolUnavailableException("get_my_bookings",
                        new IllegalStateException("connection refused"));
        when(mcpToolClient.callTool(eq(TOKEN), eq("get_my_bookings"), anyMap()))
                .thenThrow(unavailable);
        AssistantMcpTools tools = new AssistantMcpTools(mcpToolClient, TOKEN);

        assertThrows(McpToolUnavailableException.class, tools::getMyBookings);
        assertThrows(McpToolUnavailableException.class, tools::throwIfMcpCallFailed);
    }
}
