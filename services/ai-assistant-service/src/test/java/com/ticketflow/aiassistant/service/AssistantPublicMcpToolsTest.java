package com.ticketflow.aiassistant.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ticketflow.aiassistant.client.McpToolClient;
import java.lang.reflect.Method;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.annotation.Tool;

class AssistantPublicMcpToolsTest {

    @Test
    void anonymousToolSetContainsOnlyPublicEventTools() {
        long toolCount = Arrays.stream(AssistantPublicMcpTools.class.getDeclaredMethods())
                .filter(method -> method.isAnnotationPresent(Tool.class))
                .count();

        assertEquals(2, toolCount);
        assertEquals(0, Arrays.stream(AssistantPublicMcpTools.class.getDeclaredMethods())
                .map(Method::getName)
                .filter(name -> name.contains("Booking"))
                .count());
    }

    @Test
    void publicCallsPassNoBearerToken() {
        McpToolClient client = org.mockito.Mockito.mock(McpToolClient.class);
        AssistantPublicMcpTools tools = new AssistantPublicMcpTools(client);

        tools.getPublicEvent(7L);

        org.mockito.Mockito.verify(client).callTool(null, "get_public_event", java.util.Map.of("eventId", 7L));
    }
}
