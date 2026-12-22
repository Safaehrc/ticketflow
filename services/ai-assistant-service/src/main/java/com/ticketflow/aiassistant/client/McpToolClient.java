package com.ticketflow.aiassistant.client;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import java.time.Duration;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class McpToolClient {

    private final String endpoint;

    public McpToolClient(@Value("${ticketflow.mcp.url}") String endpoint) {
        this.endpoint = endpoint;
    }

    public Object callTool(String bearerToken, String toolName, Map<String, Object> arguments) {
        var transport = HttpClientStreamableHttpTransport.builder(endpoint)
                .httpRequestCustomizer((request, method, uri, body, context) -> {
                    if (bearerToken != null && !bearerToken.isBlank()) {
                        request.header("Authorization", "Bearer " + bearerToken);
                    }
                })
                .build();

        try (McpSyncClient client = McpClient.sync(transport)
                .requestTimeout(Duration.ofSeconds(30))
                .build()) {
            client.initialize();
            CallToolResult result = client.callTool(CallToolRequest.builder(toolName)
                    .arguments(arguments)
                    .build());
            if (Boolean.TRUE.equals(result.isError())) {
                String errorMessage = result.content().stream()
                        .filter(TextContent.class::isInstance)
                        .map(TextContent.class::cast)
                        .map(TextContent::text)
                        .collect(Collectors.joining("; "));
                throw new McpToolCallException(toolName,
                        errorMessage.isBlank() ? "MCP tool returned an error" : errorMessage);
            }
            return result.structuredContent() != null ? result.structuredContent() : result.content();
        } catch (McpToolCallException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new McpToolCallException(toolName, "MCP server is unavailable", exception);
        }
    }
}
