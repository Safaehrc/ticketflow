package com.ticketflow.aiassistant.telegram;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;

@Service
public class TelegramLinkService {

    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 10;
    private static final Duration CODE_LIFETIME = Duration.ofMinutes(5);

    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();
    private final Map<String, PendingLink> pendingLinks = new HashMap<>();
    private final Map<Long, LinkedAccount> linkedAccounts = new HashMap<>();

    public TelegramLinkService(Clock clock) {
        this.clock = clock;
    }

    public synchronized LinkChallenge createLink(String subject, String bearerToken, Instant tokenExpiresAt) {
        Instant now = clock.instant();
        if (subject == null || subject.isBlank() || bearerToken == null || bearerToken.isBlank()
                || tokenExpiresAt == null || !tokenExpiresAt.isAfter(now)) {
            throw new IllegalArgumentException("A valid authenticated session is required");
        }

        removeExpired(now);
        pendingLinks.values().removeIf(pending -> pending.subject().equals(subject));

        String code;
        do {
            code = generateCode();
        } while (pendingLinks.containsKey(code));

        Instant expiresAt = now.plus(CODE_LIFETIME);
        if (tokenExpiresAt.isBefore(expiresAt)) {
            expiresAt = tokenExpiresAt;
        }
        pendingLinks.put(code, new PendingLink(subject, bearerToken, expiresAt, tokenExpiresAt));
        return new LinkChallenge(code, expiresAt);
    }

    public synchronized LinkResult link(String code, long telegramUserId) {
        if (code == null || code.isBlank() || telegramUserId < 1) {
            return LinkResult.INVALID_CODE;
        }

        Instant now = clock.instant();
        removeExpired(now);
        PendingLink pending = pendingLinks.remove(code.trim().toUpperCase());
        if (pending == null || !pending.expiresAt().isAfter(now)) {
            return LinkResult.INVALID_CODE;
        }

        LinkedAccount current = linkedAccounts.get(telegramUserId);
        if (current != null && !current.subject().equals(pending.subject())) {
            return LinkResult.ALREADY_LINKED;
        }

        linkedAccounts.values().removeIf(linked -> linked.subject().equals(pending.subject()));
        linkedAccounts.put(telegramUserId,
                new LinkedAccount(pending.subject(), pending.bearerToken(), pending.tokenExpiresAt()));
        return LinkResult.LINKED;
    }

    public synchronized Optional<LinkedAccount> findActiveAccount(long telegramUserId) {
        LinkedAccount linked = linkedAccounts.get(telegramUserId);
        if (linked == null) {
            return Optional.empty();
        }
        if (!linked.expiresAt().isAfter(clock.instant())) {
            linkedAccounts.remove(telegramUserId);
            return Optional.empty();
        }
        return Optional.of(linked);
    }

    public synchronized boolean unlinkTelegramUser(long telegramUserId) {
        return linkedAccounts.remove(telegramUserId) != null;
    }

    public synchronized void unlinkSubject(String subject) {
        pendingLinks.values().removeIf(pending -> pending.subject().equals(subject));
        linkedAccounts.values().removeIf(linked -> linked.subject().equals(subject));
    }

    private void removeExpired(Instant now) {
        pendingLinks.values().removeIf(pending -> !pending.expiresAt().isAfter(now));
        linkedAccounts.values().removeIf(linked -> !linked.expiresAt().isAfter(now));
    }

    private String generateCode() {
        char[] code = new char[CODE_LENGTH];
        for (int i = 0; i < code.length; i++) {
            code[i] = CODE_ALPHABET.charAt(secureRandom.nextInt(CODE_ALPHABET.length()));
        }
        return new String(code);
    }

    public record LinkChallenge(String code, Instant expiresAt) { }

    public record LinkedAccount(String subject, String bearerToken, Instant expiresAt) { }

    public enum LinkResult {
        LINKED,
        INVALID_CODE,
        ALREADY_LINKED
    }

    private record PendingLink(
            String subject, String bearerToken, Instant expiresAt, Instant tokenExpiresAt) { }
}
