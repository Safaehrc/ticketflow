package com.ticketflow.bookingservice.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketflow.bookingservice.entities.BookingEventOutbox;
import com.ticketflow.bookingservice.repos.BookingEventOutboxRepo;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

class BookingEventOutboxRetryTest {

    @Test
    void retainsEventAndSchedulesRetryWhenKafkaIsUnavailable() {
        BookingEventOutboxRepo outbox = mock(BookingEventOutboxRepo.class);
        KafkaTemplate<String, Object> kafkaTemplate = mock(KafkaTemplate.class);
        BookingEventOutbox event = new BookingEventOutbox(
                "evt-refund-1", "BookingRefunded", "BK-123", "{\"eventType\":\"BookingRefunded\"}");
        when(outbox.findTop50ByPublishedAtIsNullAndNextAttemptAtBeforeOrderByCreatedAtAsc(any()))
                .thenReturn(List.of(event));
        CompletableFuture<SendResult<String, Object>> failedSend = new CompletableFuture<>();
        failedSend.completeExceptionally(new IllegalStateException("broker unavailable"));
        when(kafkaTemplate.send(anyString(), anyString(), any())).thenReturn(failedSend);

        BookingEventOutboxDispatcher dispatcher = new BookingEventOutboxDispatcher(
                outbox, kafkaTemplate, new ObjectMapper(), "ticketflow.bookings");
        dispatcher.dispatchPendingEvents();

        assertThat(event.getPublishedAt()).isNull();
        assertThat(event.getAttempts()).isEqualTo(1);
        assertThat(event.getNextAttemptAt()).isAfter(Instant.now());
        verify(outbox).save(event);
    }
}
