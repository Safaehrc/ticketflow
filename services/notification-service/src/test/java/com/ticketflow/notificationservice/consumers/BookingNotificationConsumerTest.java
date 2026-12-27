package com.ticketflow.notificationservice.consumers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketflow.notificationservice.entities.NotificationLog;
import com.ticketflow.notificationservice.repos.NotificationLogRepo;
import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class BookingNotificationConsumerTest {

    @Test
    void recordsSimulationNoticeForRefundEvent() {
        NotificationLogRepo repository = mock(NotificationLogRepo.class);
        when(repository.findByEventId("evt-refund-1")).thenReturn(Optional.empty());
        when(repository.save(any(NotificationLog.class))).thenAnswer(invocation -> invocation.getArgument(0));
        BookingNotificationConsumer consumer =
                new BookingNotificationConsumer(repository, new ObjectMapper());

        consumer.onBookingEvent(Map.of(
                "eventId", "evt-refund-1",
                "eventType", "BookingRefunded",
                "aggregateId", "BK-123",
                "payload", Map.of(
                        "customerId", 7,
                        "customerSubject", "customer-subject",
                        "eventTitle", "Concert",
                        "totalPrice", new BigDecimal("120.00"))));

        ArgumentCaptor<NotificationLog> notification = ArgumentCaptor.forClass(NotificationLog.class);
        verify(repository).save(notification.capture());
        assertThat(notification.getValue().getSubject()).contains("Remboursement simulé");
        assertThat(notification.getValue().getContent())
                .contains("Remboursement simulé", "Aucun versement bancaire réel");
    }
}
