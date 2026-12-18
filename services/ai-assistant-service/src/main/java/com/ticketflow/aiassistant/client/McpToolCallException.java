package com.ticketflow.aiassistant.client;

public class McpToolCallException extends RuntimeException {

    private final String toolName;

    public McpToolCallException(String toolName, String message) {
        super(message);
        this.toolName = toolName;
    }

    public McpToolCallException(String toolName, String message, Throwable cause) {
        super(message, cause);
        this.toolName = toolName;
    }

    public String toolName() {
        return toolName;
    }
}
