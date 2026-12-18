package com.ticketflow.aiassistant.client;

public class McpToolUnavailableException extends McpToolCallException {

    public McpToolUnavailableException(String toolName, Throwable cause) {
        super(toolName, "mcp-tool-server is unavailable", cause);
    }
}
