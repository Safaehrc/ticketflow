package com.ticketflow.aiassistant.telegram;

import com.ticketflow.aiassistant.telegram.TelegramLinkService.LinkChallenge;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/assistant/telegram/link")
public class TelegramLinkController {

    private final TelegramLinkService telegramLinkService;

    public TelegramLinkController(TelegramLinkService telegramLinkService) {
        this.telegramLinkService = telegramLinkService;
    }

    @PostMapping
    public LinkResponse createLink(@AuthenticationPrincipal Jwt caller) {
        if (caller == null || caller.getSubject() == null || caller.getExpiresAt() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "An authenticated session is required");
        }
        LinkChallenge challenge = telegramLinkService.createLink(
                caller.getSubject(), caller.getTokenValue(), caller.getExpiresAt());
        return new LinkResponse(challenge.code(), challenge.expiresAt(),
                "Send /link " + challenge.code() + " to the TicketFlow Telegram bot within 5 minutes.");
    }

    @DeleteMapping
    public void revokeLink(@AuthenticationPrincipal Jwt caller) {
        if (caller == null || caller.getSubject() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "An authenticated session is required");
        }
        telegramLinkService.unlinkSubject(caller.getSubject());
    }

    public record LinkResponse(String code, Instant expiresAt, String instructions) { }
}
