package com.ticketflow.aiassistant.telegram;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class TelegramUpdateDeduplicator {

    private static final Duration RETENTION = Duration.ofHours(24);
    private static final int MAX_PROCESSED_UPDATES = 10_000;
    private static final int MAX_IN_FLIGHT_UPDATES = 1_000;

    private final Clock clock;
    private final Map<Long, Instant> processedUpdates = new LinkedHashMap<>();
    private final Set<Long> inFlightUpdates = new HashSet<>();

    public TelegramUpdateDeduplicator(Clock clock) {
        this.clock = clock;
    }

    public synchronized ClaimResult claim(long updateId) {
        Instant now = clock.instant();
        processedUpdates.values().removeIf(processedAt -> !processedAt.plus(RETENTION).isAfter(now));
        if (processedUpdates.containsKey(updateId)) {
            return ClaimResult.ALREADY_PROCESSED;
        }
        if (inFlightUpdates.contains(updateId)) {
            return ClaimResult.IN_PROGRESS;
        }
        if (inFlightUpdates.size() >= MAX_IN_FLIGHT_UPDATES) {
            return ClaimResult.AT_CAPACITY;
        }
        if (processedUpdates.size() >= MAX_PROCESSED_UPDATES) {
            return ClaimResult.AT_CAPACITY;
        }
        inFlightUpdates.add(updateId);
        return ClaimResult.CLAIMED;
    }

    public synchronized void complete(long updateId) {
        inFlightUpdates.remove(updateId);
        processedUpdates.put(updateId, clock.instant());
    }

    public synchronized void release(long updateId) {
        inFlightUpdates.remove(updateId);
    }

    public enum ClaimResult {
        CLAIMED,
        ALREADY_PROCESSED,
        IN_PROGRESS,
        AT_CAPACITY
    }
}
