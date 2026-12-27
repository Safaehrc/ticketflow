package com.ticketflow.bookingservice.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketflow.bookingservice.entities.BookingEventOutbox;
import com.ticketflow.bookingservice.repos.BookingEventOutboxRepo;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.serializer.JsonSerializer;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest(classes = {
        BookingEventOutboxDispatcher.class,
        BookingEventOutboxDispatcherTest.KafkaTestConfig.class
})
@EmbeddedKafka(
        partitions = 1,
        topics = {"ticketflow.bookings"},
        bootstrapServersProperty = "spring.kafka.bootstrap-servers"
)
@DirtiesContext
@TestPropertySource(properties = "ticketflow.kafka.topics.bookings=ticketflow.bookings")
class BookingEventOutboxDispatcherTest {

    @TestConfiguration
    static class KafkaTestConfig {

        @Bean
        KafkaTemplate<String, Object> kafkaTemplate(EmbeddedKafkaBroker broker) {
            Map<String, Object> producerProps = new HashMap<>();
            producerProps.put("bootstrap.servers", broker.getBrokersAsString());
            producerProps.put("key.serializer", StringSerializer.class);
            producerProps.put("value.serializer", JsonSerializer.class);
            producerProps.put(JsonSerializer.ADD_TYPE_INFO_HEADERS, false);
            return new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(producerProps));
        }

        @Bean
        BookingEventOutboxRepo outboxRepo() {
            return mock(BookingEventOutboxRepo.class);
        }

        @Bean
        ObjectMapper objectMapper() {
            return new ObjectMapper();
        }
    }

    @Autowired
    private EmbeddedKafkaBroker embeddedKafka;

    @Autowired
    private BookingEventOutboxRepo outbox;

    @Autowired
    private BookingEventOutboxDispatcher dispatcher;

    @Test
    void dispatchesPendingRefundAndMarksOutboxEntryPublished() {
        String payload = """
                {
                  "eventId": "evt-refund-1",
                  "eventType": "BookingRefunded",
                  "schemaVersion": "1.0",
                  "timestamp": "2026-12-23T17:00:00Z",
                  "aggregateId": "BK-123",
                  "correlationId": "corr-1",
                  "payload": {"bookingReference": "BK-123", "status": "REFUNDED"}
                }
                """;
        BookingEventOutbox event = new BookingEventOutbox(
                "evt-refund-1", "BookingRefunded", "BK-123", payload);
        when(outbox.findTop50ByPublishedAtIsNullAndNextAttemptAtBeforeOrderByCreatedAtAsc(any()))
                .thenReturn(List.of(event));

        Map<String, Object> consumerProps = KafkaTestUtils.consumerProps(
                "testGroup-outbox", "true", embeddedKafka);
        consumerProps.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        consumerProps.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        consumerProps.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);

        try (Consumer<String, String> consumer =
                     new DefaultKafkaConsumerFactory<String, String>(consumerProps).createConsumer()) {
            consumer.subscribe(List.of("ticketflow.bookings"));
            dispatcher.dispatchPendingEvents();

            var records = KafkaTestUtils.getRecords(consumer, Duration.ofSeconds(10));
            assertThat(records.count()).isEqualTo(1);
            var record = records.iterator().next();
            assertThat(record.key()).isEqualTo("BK-123");
            assertThat(record.value()).contains("BookingRefunded", "evt-refund-1");
            assertThat(event.getPublishedAt()).isNotNull();
            verify(outbox).save(event);
        }
    }
}
