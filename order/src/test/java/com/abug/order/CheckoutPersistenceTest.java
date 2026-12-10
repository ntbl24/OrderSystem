package com.abug.order;

import com.abug.order.application.port.out.CheckoutStore;
import com.abug.order.domain.model.CheckoutSaga;
import com.abug.order.infrastructure.persistence.*;
import java.time.*;
import java.util.*;

import com.abug.order.infrastructure.persistence.adapter.JpaCheckoutMessages;
import com.abug.order.infrastructure.persistence.adapter.JpaCheckoutStore;
import com.abug.order.infrastructure.persistence.jpa.CheckoutOutboxJpaRepository;
import com.abug.order.infrastructure.persistence.jpa.CheckoutSagaJpaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.*;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import static org.assertj.core.api.Assertions.*;

@DataJpaTest
@Import({JpaCheckoutStore.class, JpaCheckoutMessages.class,CheckoutOutboxDelivery.class,CheckoutPersistenceTest.Config.class})
@Transactional(propagation=Propagation.NOT_SUPPORTED)
class CheckoutPersistenceTest {
    @org.springframework.boot.test.context.TestConfiguration static class Config {
        @Bean ObjectMapper json() {return JsonMapper.builder().build();}
        @Bean @Primary Clock checkoutTestClock() {return Clock.fixed(Instant.parse("2026-12-08T10:00:00Z"),ZoneOffset.UTC);}
    }
    @Autowired CheckoutStore store;
    @Autowired JpaCheckoutMessages messages;
    @Autowired CheckoutOutboxDelivery delivery;
    @Autowired Clock clock;
    @Autowired
    CheckoutSagaJpaRepository sagaRows;
    @Autowired
    CheckoutOutboxJpaRepository outboxRows;
    @org.junit.jupiter.api.AfterEach void cleanup() {outboxRows.deleteAll();sagaRows.deleteAll();}
    private CheckoutSaga saga(String key) {
        return CheckoutSaga.start(UUID.fromString("00000000-0000-0000-0000-000000000001"),UUID.randomUUID(),key,"fingerprint",1,100000,"VND","vnpay",null,clock.instant());
    }
    @Test void durableCheckpoint_shouldRestoreStateAndOperationAfterReload() {
        var s=saga("persist-checkpoint");store.create(s);
        store.locked(s.getId(),live -> {live.compensate("PRICE_CHANGED",clock.instant());return null;});
        var restored=store.find(s.getId()).orElseThrow();
        assertThat(restored.getStep()).isEqualTo(CheckoutSaga.Step.UNLOCK_CART);
        assertThat(restored.getOperationId()).isEqualTo(s.getId()+":UNLOCK_CART");
        assertThat(restored.getError()).isEqualTo("PRICE_CHANGED");
    }
    @Test void staleLease_shouldNotCheckpointAfterTakeover() {
        var s=saga("stale-lease");store.create(s);
        var claim=store.claim(clock.instant()).orElseThrow();
        // A forged/stale token can never mutate the currently claimed row.
        var stale=new CheckoutStore.Claim(claim.id(),UUID.randomUUID(),claim.saga());
        assertThat(store.fenced(stale,live -> {live.review("BAD",clock.instant());return null;})).isFalse();
        assertThat(store.find(claim.id()).orElseThrow().getStep()).isNotEqualTo(CheckoutSaga.Step.REVIEW);
        store.fenced(claim,live -> {live.failed(clock.instant());return null;});
    }
    @Test void commandRetry_shouldRedeliverSameEnvelopeAfterBrokerAck() {
        var s=saga("outbox-retry");s.move(CheckoutSaga.Step.UNLOCK_CART,clock.instant());
        messages.command(s,"cart","UnlockCart",Map.of("cartId",s.getCartId(),"buyerId",s.getBuyerId()));
        var first=delivery.claim().orElseThrow();delivery.finish(first,true);
        messages.command(s,"cart","UnlockCart",Map.of("cartId",s.getCartId(),"buyerId",s.getBuyerId()));
        var second=delivery.claim().orElseThrow();
        assertThat(second.id()).isEqualTo(first.id());assertThat(second.body()).isEqualTo(first.body());
        assertThat(second.key()).isEqualTo(s.getId().toString());delivery.finish(second,true);
    }
    @Test void senderFailure_shouldRetainUnpublishedMessageForRetry() {
        var s=saga("outbox-failure");s.move(CheckoutSaga.Step.UNLOCK_CART,clock.instant());
        messages.command(s,"cart","UnlockCart",Map.of("cartId",s.getCartId(),"buyerId",s.getBuyerId()));
        var first=delivery.claim().orElseThrow();delivery.finish(first,false);
        assertThat(delivery.claim()).isEmpty();
    }
}
