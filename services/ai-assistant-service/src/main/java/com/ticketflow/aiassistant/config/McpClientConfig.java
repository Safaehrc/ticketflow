package com.ticketflow.aiassistant.config;

import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import org.springframework.ai.mcp.customizer.McpClientCustomizer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class McpClientConfig {

    @Bean
    McpClientCustomizer<HttpClientStreamableHttpTransport.Builder> mcpBearerTokenCustomizer(
            @Value("${MCP_BEARER_TOKEN:}") String token) {
        String normalized = normalizeToken(token);
        return (clientName, builder) -> {
            if ("ticketflow".equals(clientName) && !normalized.isBlank()) {
                builder.httpRequestCustomizer((request, method, uri, body, context) ->
                        request.header("Authorization", "Bearer " + normalized));
            }
        };
    }

    static String normalizeToken(String token) {
        return token == null
                ? ""
                : token.replaceAll("\\s+", "").replaceFirst("(?i)^Bearer", "");
    }
}
