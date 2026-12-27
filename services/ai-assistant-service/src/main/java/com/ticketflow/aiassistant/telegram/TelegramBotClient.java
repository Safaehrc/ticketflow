package com.ticketflow.aiassistant.telegram;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
public class TelegramBotClient {

    private final RestClient restClient;
    private final String botToken;
    private final ObjectMapper objectMapper;

    public TelegramBotClient(
            ObjectMapper objectMapper,
            @Value("${ticketflow.telegram.bot-token:}") String botToken,
            @Value("${ticketflow.telegram.api-base-url:https://api.telegram.org}") String apiBaseUrl) {
        JdkClientHttpRequestFactory requestFactory =
                new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(5))
                        .build());
        requestFactory.setReadTimeout(Duration.ofSeconds(10));
        this.restClient = RestClient.builder()
                .baseUrl(apiBaseUrl)
                .requestFactory(requestFactory)
                .build();
        this.botToken = botToken;
        this.objectMapper = objectMapper;
    }

    public void sendMessage(long chatId, String text) {
        if (botToken.isBlank()) {
            throw new TelegramApiException("Telegram Bot API is not configured");
        }
        try {
            byte[] requestBody = objectMapper.writeValueAsBytes(Map.of("chat_id", chatId, "text", text));
            String responseBody = restClient.post()
                    .uri("/bot{token}/sendMessage", botToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(requestBody)
                    .retrieve()
                    .body(String.class);
            JsonNode response = objectMapper.readTree(responseBody);
            if (response == null || !response.path("ok").asBoolean(false)) {
                throw new TelegramApiException("Telegram Bot API rejected the message");
            }
        } catch (RestClientException | JacksonException exception) {
            throw new TelegramApiException("Telegram Bot API is unavailable", exception);
        }
    }

    public static class TelegramApiException extends RuntimeException {

        public TelegramApiException(String message) {
            super(message);
        }

        public TelegramApiException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
