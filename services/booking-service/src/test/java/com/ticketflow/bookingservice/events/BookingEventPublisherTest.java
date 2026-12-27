package com.ticketflow.bookingservice.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketflow.bookingservice.entities.Booking;
import com.ticketflow.bookingservice.entities.BookingEventOutbox;
import com.ticketflow.bookingservice.entities.BookingStatus;
import com.ticketflow.bookingservice.repos.BookingEventOutboxRepo;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class BookingEventPublisherTest {

    @Test
    void storesRefundEventInOutboxWithStableEventPayload() throws Exception {
        BookingEventOutboxRepo outbox = mock(BookingEventOutboxRepo.class);
        ObjectMapper objectMapper = mock(ObjectMapper.class);
        String payload = "{\"eventType\":\"BookingRefunded\",\"aggregateId\":\"BK-123\"}";
        when(objectMapper.writeValueAsString(any())).thenReturn(payload);
        when(outbox.save(any(BookingEventOutbox.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        BookingEventPublisher publisher = new BookingEventPublisher(outbox, objectMapper, "ticketflow.bookings");
        Booking booking = new Booking(
                "BK-123", 1L, 10L, "Concert", 1L, "STANDARD",
                BigDecimal.valueOf(50), BigDecimal.valueOf(50), 1,
                BookingStatus.REFUNDED, null, Instant.now(), Instant.now());

        publisher.publishRefunded(booking);

        ArgumentCaptor<BookingEventOutbox> event = ArgumentCaptor.forClass(BookingEventOutbox.class);
        verify(outbox).save(event.capture());
        assertThat(event.getValue().getEventType()).isEqualTo("BookingRefunded");
        assertThat(event.getValue().getAggregateId()).isEqualTo("BK-123");
        assertThat(event.getValue().getPayload()).contains("BookingRefunded", "BK-123");
    }
}
