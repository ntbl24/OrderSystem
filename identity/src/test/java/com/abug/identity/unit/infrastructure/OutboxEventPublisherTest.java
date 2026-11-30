package com.abug.identity.unit.infrastructure;

import com.abug.event.dto.EventMetadata;
import com.abug.event.dto.NotificationEvent;
import com.abug.identity.application.port.out.OutboxRepository;
import com.abug.identity.domain.OutboxEvent;
import com.abug.identity.infrastructure.external.messaging.OutboxEventPublisher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OutboxEventPublisherTest {
    @Mock
    private OutboxRepository outboxRepository;

    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private OutboxEventPublisher publisher;

    @Test
    void publish_whenEventValid_shouldSerializePayloadAndSaveOutboxEvent() {
        // Given
        UUID eventId = UUID.randomUUID();
        UUID aggregateId = UUID.randomUUID();
        var event = new NotificationEvent(
                eventId.toString(), "EMAIL", "user@example.com", null, null, "Welcome", "Hello");
        var metadata = new EventMetadata(aggregateId.toString(), "USER", "notification-delivery");
        when(objectMapper.writeValueAsString(event)).thenReturn("{\"eventId\":\"" + eventId + "\"}");

        // When
        publisher.publish(event, metadata);

        // Then
        ArgumentCaptor<OutboxEvent> captor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxRepository).save(captor.capture());
        OutboxEvent saved = captor.getValue();
        assertThat(saved.getId().value()).isEqualTo(eventId);
        assertThat(saved.getAggregateId()).isEqualTo(aggregateId);
        assertThat(saved.getAggregateType()).isEqualTo("USER");
        assertThat(saved.getEventType()).isEqualTo("NotificationRequest");
        assertThat(saved.getPayload()).isEqualTo("{\"eventId\":\"" + eventId + "\"}");
        assertThat(saved.isPublished()).isFalse();
    }

    @Test
    void publish_whenAggregateIdInvalidUuid_shouldThrowIllegalStateAndNotSave() {
        // Given
        var event = new NotificationEvent(
                UUID.randomUUID().toString(), "EMAIL", "user@example.com", null, null, "Welcome", "Hello");
        var metadata = new EventMetadata("not-a-uuid", "USER", "notification-delivery");

        // When / Then
        assertThatThrownBy(() -> publisher.publish(event, metadata))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Cannot create outbox event");
        verifyNoInteractions(outboxRepository);
    }

    @Test
    void publish_whenSerializationFails_shouldThrowIllegalStateAndNotSave() {
        // Given
        var event = new NotificationEvent(
                UUID.randomUUID().toString(), "EMAIL", "user@example.com", null, null, "Welcome", "Hello");
        var metadata = new EventMetadata(UUID.randomUUID().toString(), "USER", "notification-delivery");
        when(objectMapper.writeValueAsString(any())).thenThrow(new RuntimeException("boom"));

        // When / Then
        assertThatThrownBy(() -> publisher.publish(event, metadata))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Cannot create outbox event");
        verifyNoInteractions(outboxRepository);
    }
}

