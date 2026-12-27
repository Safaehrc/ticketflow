package com.ticketflow.aiassistant.telegram;

import com.ticketflow.aiassistant.telegram.TelegramUpdateDeduplicator.ClaimResult;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@RestController
public class TelegramWebhookController {

    private final ObjectMapper objectMapper;
    private final TelegramWebhookService telegramWebhookService;
    private final TelegramUpdateDeduplicator deduplicator;
    private final byte[] expectedSecret;

    public TelegramWebhookController(
            ObjectMapper objectMapper,
            TelegramWebhookService telegramWebhookService,
            TelegramUpdateDeduplicator deduplicator,
            @Value("${ticketflow.telegram.webhook-secret:}") String webhookSecret) {
        this.objectMapper = objectMapper;
        this.telegramWebhookService = telegramWebhookService;
        this.deduplicator = deduplicator;
        this.expectedSecret = webhookSecret.getBytes(StandardCharsets.UTF_8);
    }

    @PostMapping("/webhooks/telegram")
    public ResponseEntity<Void> receive(
            @RequestHeader(name = "X-Telegram-Bot-Api-Secret-Token", required = false) String secret,
            @RequestBody byte[] payload) {
        if (expectedSecret.length == 0) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Telegram webhook is not configured");
        }
        if (secret == null || !MessageDigest.isEqual(
                expectedSecret, secret.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid Telegram webhook secret");
        }

        JsonNode update;
        try {
            update = objectMapper.readTree(new String(payload, StandardCharsets.UTF_8));
        } catch (JacksonException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid Telegram update");
        }
        if (update == null || !update.isObject()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid Telegram update");
        }
        JsonNode updateIdNode = update.get("update_id");
        if (updateIdNode == null || !updateIdNode.isIntegralNumber()
                || !updateIdNode.canConvertToLong() || updateIdNode.longValue() < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid Telegram update_id");
        }

        long updateId = updateIdNode.longValue();
        ClaimResult claim = deduplicator.claim(updateId);
        if (claim == ClaimResult.ALREADY_PROCESSED) {
            return ResponseEntity.ok().build();
        }
        if (claim != ClaimResult.CLAIMED) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        }

        boolean completed = false;
        try {
            telegramWebhookService.process(update);
            deduplicator.complete(updateId);
            completed = true;
            return ResponseEntity.ok().build();
        } catch (TelegramBotClient.TelegramApiException exception) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        } finally {
            if (!completed) {
                deduplicator.release(updateId);
            }
        }
    }
}
