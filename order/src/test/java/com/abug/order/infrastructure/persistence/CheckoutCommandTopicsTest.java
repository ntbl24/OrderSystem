package com.abug.order.infrastructure.persistence;

import com.abug.order.domain.model.CheckoutSaga;
import java.time.*;
import java.util.*;

import com.abug.order.infrastructure.persistence.adapter.JpaCheckoutMessages;
import com.abug.order.infrastructure.persistence.entity.CheckoutOutboxEntity;
import com.abug.order.infrastructure.persistence.jpa.CheckoutOutboxJpaRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CheckoutCommandTopicsTest {
    @Test void newCommand_shouldUseConfiguredParticipantTopic() {
        var rows=mock(CheckoutOutboxJpaRepository.class);
        var now=Instant.parse("2026-12-09T10:00:00Z");
        var messages=new JpaCheckoutMessages(rows,JsonMapper.builder().build(),Clock.fixed(now,ZoneOffset.UTC));
        ReflectionTestUtils.setField(messages,"inventoryTopic","deployment.inventory.commands");
        var saga=CheckoutSaga.start(UUID.fromString("00000000-0000-0000-0000-000000000001"),
                UUID.fromString("00000000-0000-0000-0000-000000000002"),"request","hash",1,100000,"VND","vnpay",null,now);
        messages.command(saga,"inventory","ReserveInventory",Map.of("referenceId","order-reference"));
        var saved=ArgumentCaptor.forClass(CheckoutOutboxEntity.class);verify(rows).save(saved.capture());
        assertThat(saved.getValue().getTopic()).isEqualTo("deployment.inventory.commands");
    }
    @Test void unknownParticipant_shouldRejectWithoutWritingOutbox() {
        var rows=mock(CheckoutOutboxJpaRepository.class);
        var now=Instant.parse("2026-12-09T10:00:00Z");
        var messages=new JpaCheckoutMessages(rows,JsonMapper.builder().build(),Clock.fixed(now,ZoneOffset.UTC));
        var saga=CheckoutSaga.start(UUID.fromString("00000000-0000-0000-0000-000000000001"),
                UUID.fromString("00000000-0000-0000-0000-000000000002"),"request","hash",1,100000,"VND","vnpay",null,now);
        assertThatThrownBy(()->messages.command(saga,"unrecognized","ReserveInventory",Map.of()))
                .isInstanceOf(IllegalArgumentException.class);
        verify(rows,never()).save(any());
    }
}
