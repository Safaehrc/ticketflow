package com.ticketflow.aiassistant.telegram;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

class TelegramWebhookControllerTest {

    private TelegramWebhookService webhookService;
    private TelegramWebhookController controller;

    @BeforeEach
    void setUp() {
        webhookService = org.mockito.Mockito.mock(TelegramWebhookService.class);
        TelegramUpdateDeduplicator deduplicator = new TelegramUpdateDeduplicator(
                Clock.fixed(Instant.parse("2026-12-18T14:00:00Z"), ZoneOffset.UTC));
        controller = new TelegramWebhookController(
                new ObjectMapper(), webhookService, deduplicator, "webhook-secret");
    }

    @Test
    void validatesSecretAndProcessesOnlyOnce() {
        byte[] update = "{\"update_id\":17,\"message\":{}}".getBytes(StandardCharsets.UTF_8);

        assertEquals(200, controller.receive("webhook-secret", update).getStatusCode().value());
        assertEquals(200, controller.receive("webhook-secret", update).getStatusCode().value());

        verify(webhookService).process(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void processesDifferentUpdateIdsIndependently() {
        byte[] first = "{\"update_id\":17}".getBytes(StandardCharsets.UTF_8);
        byte[] second = "{\"update_id\":18}".getBytes(StandardCharsets.UTF_8);

        assertEquals(200, controller.receive("webhook-secret", first).getStatusCode().value());
        assertEquals(200, controller.receive("webhook-secret", second).getStatusCode().value());

        verify(webhookService, org.mockito.Mockito.times(2))
                .process(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void rejectsIncorrectSecretBeforeProcessingUpdate() {
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> controller.receive("wrong-secret",
                        "{\"update_id\":17}".getBytes(StandardCharsets.UTF_8)));

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
        verifyNoInteractions(webhookService);
    }

    @Test
    void rejectsMissingSecretBeforeProcessingOrClaimingAnUpdate() {
        byte[] update = "{\"update_id\":17}".getBytes(StandardCharsets.UTF_8);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> controller.receive(null, update));

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
        assertEquals(200, controller.receive("webhook-secret", update).getStatusCode().value());
        verify(webhookService).process(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void disablesWebhookWhenNoSecretIsConfigured() {
        TelegramWebhookController unconfigured = new TelegramWebhookController(
                new ObjectMapper(), webhookService,
                new TelegramUpdateDeduplicator(
                        Clock.fixed(Instant.parse("2026-12-18T14:00:00Z"), ZoneOffset.UTC)),
                "");

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> unconfigured.receive("any-secret",
                        "{\"update_id\":17}".getBytes(StandardCharsets.UTF_8)));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, exception.getStatusCode());
        verifyNoInteractions(webhookService);
    }

    @Test
    void rejectsPayloadWithoutAnUpdateId() {
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> controller.receive("webhook-secret", "{\"message\":{}}".getBytes(StandardCharsets.UTF_8)));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verifyNoInteractions(webhookService);
    }

    @Test
    void rejectsNonObjectJsonUpdates() {
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> controller.receive("webhook-secret", "17".getBytes(StandardCharsets.UTF_8)));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verifyNoInteractions(webhookService);
    }

    @Test
    void releasesAnUpdateWhenTelegramCannotSendTheReply() {
        doThrow(new TelegramBotClient.TelegramApiException("Telegram unavailable"))
                .doNothing()
                .when(webhookService).process(any());
        byte[] update = "{\"update_id\":18,\"message\":{}}".getBytes(StandardCharsets.UTF_8);

        assertEquals(503, controller.receive("webhook-secret", update).getStatusCode().value());
        assertEquals(200, controller.receive("webhook-secret", update).getStatusCode().value());

        verify(webhookService, org.mockito.Mockito.times(2)).process(any());
    }
}
