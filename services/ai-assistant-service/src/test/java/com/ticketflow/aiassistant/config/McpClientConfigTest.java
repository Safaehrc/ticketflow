package com.ticketflow.aiassistant.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class McpClientConfigTest {

    @Test
    void normalizeTokenRemovesWhitespaceAndBearerPrefix() {
        assertEquals("eyJhbGciOi.test", McpClientConfig.normalizeToken("  Bearer \neyJhbGciOi.test \t"));
    }

    @Test
    void normalizeTokenReturnsEmptyForMissingToken() {
        assertEquals("", McpClientConfig.normalizeToken(null));
        assertEquals("", McpClientConfig.normalizeToken(" \r\n\t"));
    }
}
