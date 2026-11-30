package com.abug.identity.unit.infrastructure;

import com.abug.identity.application.port.out.OutboxRepository;
import com.abug.identity.domain.EventId;
import com.abug.identity.domain.OutboxEvent;
import com.abug.identity.infrastructure.external.messaging.OutboxPublisher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OutboxPublisherTest {
    @Mock
    private OutboxRepository outboxRepository;

    @Mock
    private KafkaTemplate<String, Object> kafkaTemplate;

    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private OutboxPublisher outboxPublisher;

    @Test
    void publishPendingEvents_whenKafkaSendSucceeds_shouldMarkPublishedAndSave() {
        // Given
        UUID aggregateId = UUID.randomUUID();
        OutboxEvent event = OutboxEvent.create(
                EventId.generate(), aggregateId, "USER", "NotificationRequest",
                "notification-delivery", "{\"ok\":true}", false);
        when(outboxRepository.findTop100ByPublishedFalseOrderByCreatedAtAsc()).thenReturn(List.of(event));
        @SuppressWarnings("unchecked")
        SendResult<String, Object> sendResult = mock(SendResult.class);
        when(kafkaTemplate.send(event.getTopic(), aggregateId.toString(), "{\"ok\":true}"))
                .thenReturn(CompletableFuture.completedFuture(sendResult));

        // When
        outboxPublisher.publishPendingEvents();

        // Then
        assertThat(event.isPublished()).isTrue();
        verify(outboxRepository).save(event);
    }

    @Test
    void publishPendingEvents_whenFirstEventFails_shouldNotMarkFirstAndStillPublishSecond() {
        // Given
        UUID firstAgg = UUID.randomUUID();
        UUID secondAgg = UUID.randomUUID();
        OutboxEvent failing = OutboxEvent.create(
                EventId.generate(), firstAgg, "USER", "NotificationRequest",
                "notification-delivery", "{\"id\":1}", false);
        OutboxEvent succeeding = OutboxEvent.create(
                EventId.generate(), secondAgg, "USER", "NotificationRequest",
                "notification-delivery", "{\"id\":2}", false);
        when(outboxRepository.findTop100ByPublishedFalseOrderByCreatedAtAsc())
                .thenReturn(List.of(failing, succeeding));

        CompletableFuture<SendResult<String, Object>> failedFuture = new CompletableFuture<>();
        failedFuture.completeExceptionally(new RuntimeException("Kafka down"));
        when(kafkaTemplate.send(failing.getTopic(), firstAgg.toString(), "{\"id\":1}"))
                .thenReturn(failedFuture);

        @SuppressWarnings("unchecked")
        SendResult<String, Object> sendResult = mock(SendResult.class);
        when(kafkaTemplate.send(succeeding.getTopic(), secondAgg.toString(), "{\"id\":2}"))
                .thenReturn(CompletableFuture.completedFuture(sendResult));

        // When
        outboxPublisher.publishPendingEvents();

        // Then
        assertThat(failing.isPublished()).isFalse();
        assertThat(succeeding.isPublished()).isTrue();
        verify(outboxRepository, never()).save(failing);
        verify(outboxRepository).save(succeeding);
    }
}

