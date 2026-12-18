package com.ticketflow.aiassistant.telegram;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class TelegramUpdateDeduplicatorTest {

    @Test
    void completedUpdatesAreIgnoredAndFailedUpdatesCanBeRetried() {
        TelegramUpdateDeduplicator deduplicator = new TelegramUpdateDeduplicator(
                Clock.fixed(Instant.parse("2026-12-18T14:00:00Z"), ZoneOffset.UTC));

        assertEquals(TelegramUpdateDeduplicator.ClaimResult.CLAIMED, deduplicator.claim(7));
        assertEquals(TelegramUpdateDeduplicator.ClaimResult.IN_PROGRESS, deduplicator.claim(7));
        deduplicator.release(7);
        assertEquals(TelegramUpdateDeduplicator.ClaimResult.CLAIMED, deduplicator.claim(7));
        deduplicator.complete(7);
        assertEquals(TelegramUpdateDeduplicator.ClaimResult.ALREADY_PROCESSED, deduplicator.claim(7));
    }
}
