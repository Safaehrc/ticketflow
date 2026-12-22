package com.ticketflow.aiassistant.service;

import com.ticketflow.aiassistant.client.McpToolClient;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

@Service
public class AssistantChatService {

    private static final String SYSTEM_PROMPT = """
            You are the TicketFlow assistant. Answer in the language used by the user.
            Use the provided tools for TicketFlow event and booking information.
            Always call the relevant tool before answering questions about public events
            or the user's own bookings or reservations. For any question about the user's
            bookings or reservations, call get_my_bookings first. Never claim there are no
            bookings unless get_my_bookings has returned no bookings.
            Never invent event or booking details. Only disclose booking information returned
            for the authenticated user. Ask a concise follow-up question if required details
            such as an event or booking ID are missing.
            """;

    private final ChatClient chatClient;
    private final McpToolClient mcpToolClient;

    public AssistantChatService(ChatClient.Builder chatClientBuilder, McpToolClient mcpToolClient) {
        this.chatClient = chatClientBuilder.build();
        this.mcpToolClient = mcpToolClient;
    }

    public String chat(String message, String bearerToken) {
        AssistantMcpTools tools = new AssistantMcpTools(mcpToolClient, bearerToken);
        try {
            String answer = chatClient.prompt()
                    .system(SYSTEM_PROMPT)
                    .user(message)
                    .tools(tools)
                    .call()
                    .content();
            tools.throwIfMcpCallFailed();
            return answer;
        } catch (RuntimeException exception) {
            tools.throwIfMcpCallFailed();
            throw exception;
        }
    }
}
