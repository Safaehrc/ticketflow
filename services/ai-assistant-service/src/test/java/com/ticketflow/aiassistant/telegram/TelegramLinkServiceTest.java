package com.ticketflow.aiassistant.telegram;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TelegramLinkServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-18T14:00:00Z");

    private TelegramLinkService service;

    @BeforeEach
    void setUp() {
        service = new TelegramLinkService(Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void linksOnlyTheSessionThatGeneratedTheOneTimeCode() {
        TelegramLinkService.LinkChallenge challenge = service.createLink(
                "ticketflow-user", "user-access-token", NOW.plusSeconds(3_600));

        assertEquals(10, challenge.code().length());
        assertEquals(NOW.plusSeconds(300), challenge.expiresAt());
        assertEquals(TelegramLinkService.LinkResult.LINKED,
                service.link(challenge.code().toLowerCase(), 1234));
        assertEquals("ticketflow-user", service.findActiveAccount(1234).orElseThrow().subject());
        assertEquals("user-access-token", service.findActiveAccount(1234).orElseThrow().bearerToken());
        assertEquals(TelegramLinkService.LinkResult.INVALID_CODE,
                service.link(challenge.code(), 1234));
    }

    @Test
    void codeExpiresWithTheAuthenticatedAccessTokenWhenSoonerThanFiveMinutes() {
        Instant tokenExpiresAt = NOW.plusSeconds(60);
        TelegramLinkService.LinkChallenge challenge = service.createLink(
                "ticketflow-user", "user-access-token", tokenExpiresAt);

        assertEquals(tokenExpiresAt, challenge.expiresAt());
        service.link(challenge.code(), 1234);
        assertEquals(tokenExpiresAt, service.findActiveAccount(1234).orElseThrow().expiresAt());
    }

    @Test
    void rejectsExpiredCodesAndExpiresLinkedAccountsWithTheirAccessToken() {
        MutableClock clock = new MutableClock(NOW);
        TelegramLinkService expiringService = new TelegramLinkService(clock);
        TelegramLinkService.LinkChallenge challenge = expiringService.createLink(
                "ticketflow-user", "user-access-token", NOW.plusSeconds(3_600));

        clock.advance(Duration.ofMinutes(5).plusSeconds(1));
        assertEquals(TelegramLinkService.LinkResult.INVALID_CODE,
                expiringService.link(challenge.code(), 1234));

        TelegramLinkService.LinkChallenge accountChallenge = expiringService.createLink(
                "ticketflow-user", "short-lived-token", clock.instant().plusSeconds(60));
        assertEquals(TelegramLinkService.LinkResult.LINKED,
                expiringService.link(accountChallenge.code(), 1234));
        clock.advance(Duration.ofSeconds(61));
        assertTrue(expiringService.findActiveAccount(1234).isEmpty());
    }

    @Test
    void authenticatedUserCanRevokePendingAndActiveLinks() {
        TelegramLinkService.LinkChallenge challenge = service.createLink(
                "ticketflow-user", "user-access-token", NOW.plusSeconds(3_600));
        service.link(challenge.code(), 1234);

        service.unlinkSubject("ticketflow-user");

        assertTrue(service.findActiveAccount(1234).isEmpty());
        assertEquals(TelegramLinkService.LinkResult.INVALID_CODE, service.link(challenge.code(), 1234));
    }

    @Test
    void doesNotReplaceAnotherTicketFlowAccountOnTheSameTelegramUser() {
        TelegramLinkService.LinkChallenge first = service.createLink(
                "user-one", "token-one", NOW.plusSeconds(3_600));
        assertEquals(TelegramLinkService.LinkResult.LINKED, service.link(first.code(), 1234));

        TelegramLinkService.LinkChallenge second = service.createLink(
                "user-two", "token-two", NOW.plusSeconds(3_600));

        assertEquals(TelegramLinkService.LinkResult.ALREADY_LINKED, service.link(second.code(), 1234));
        assertEquals("user-one", service.findActiveAccount(1234).orElseThrow().subject());
    }

    private static final class MutableClock extends Clock {

        private final AtomicReference<Instant> instant;

        private MutableClock(Instant initial) {
            instant = new AtomicReference<>(initial);
        }

        private void advance(Duration duration) {
            instant.updateAndGet(current -> current.plus(duration));
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant.get();
        }
    }
}
