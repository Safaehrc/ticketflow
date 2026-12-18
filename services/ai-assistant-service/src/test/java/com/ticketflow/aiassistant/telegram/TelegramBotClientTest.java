package com.ticketflow.aiassistant.telegram;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class TelegramBotClientTest {

    private HttpServer server;
    private AtomicReference<String> requestBody;
    private AtomicReference<String> requestPath;
    private AtomicInteger responseStatus;
    private TelegramBotClient client;

    @BeforeEach
    void setUp() throws IOException {
        requestBody = new AtomicReference<>();
        requestPath = new AtomicReference<>();
        responseStatus = new AtomicInteger(200);
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            requestPath.set(exchange.getRequestURI().getPath());
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] response = "{\"ok\":true}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(responseStatus.get(), response.length);
            try (var output = exchange.getResponseBody()) {
                output.write(response);
            }
        });
        server.start();
        client = new TelegramBotClient(new ObjectMapper(), "test-token",
                "http://127.0.0.1:" + server.getAddress().getPort());
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void sendsUtf8MessageAsTelegramJson() throws Exception {
        String text = "J’ai trouvé un événement à Montréal 🎵";

        client.sendMessage(1234L, text);

        assertEquals("/bottest-token/sendMessage", requestPath.get());
        assertEquals(text, new ObjectMapper().readTree(requestBody.get()).path("text").asString());
        assertEquals(1234L, new ObjectMapper().readTree(requestBody.get()).path("chat_id").longValue());
    }

    @Test
    void wrapsTelegramServerErrorsInTheControlledClientException() {
        responseStatus.set(503);

        assertThrows(TelegramBotClient.TelegramApiException.class,
                () -> client.sendMessage(1234L, "Bonjour"));
    }

    @Test
    void refusesToCallTelegramWhenBotTokenIsMissing() {
        TelegramBotClient unconfigured = new TelegramBotClient(
                new ObjectMapper(), "", "http://127.0.0.1:" + server.getAddress().getPort());

        assertThrows(TelegramBotClient.TelegramApiException.class,
                () -> unconfigured.sendMessage(1234L, "Bonjour"));
        org.assertj.core.api.Assertions.assertThat(requestPath.get()).isNull();
    }
}
