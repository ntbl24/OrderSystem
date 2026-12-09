package com.abug.cart;

import com.abug.cart.domain.model.Cart;
import com.abug.cart.domain.valueobject.*;
import com.abug.cart.infrastructure.messaging.CartCheckoutHandler;
import com.abug.cart.infrastructure.persistence.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import java.time.Instant;
import java.util.*;
import static org.assertj.core.api.Assertions.*;

@DataJpaTest(properties="app.checkout.enabled=true")
@Import({JpaCartAdapter.class,CheckoutMessageStore.class,CartCheckoutHandler.class})
class CheckoutMessagingPersistenceTest {
    @Autowired JpaCartAdapter carts;
    @Autowired CheckoutMessageStore messages;
    @Autowired CartCheckoutHandler handler;
    @Autowired EntityManager em;
    @Autowired org.springframework.transaction.PlatformTransactionManager transactionManager;
    final UUID saga=UUID.fromString("00000000-0000-0000-0000-000000000001");
    final UUID buyer=UUID.fromString("00000000-0000-0000-0000-000000000002");
    final Instant now=Instant.parse("2026-12-05T10:00:00Z");
    Cart locked() {
        Cart cart=Cart.createForUser(UserId.of(buyer),"VND",now.plusSeconds(3600));
        cart.addItem(ProductId.of(saga),VariantId.of(saga),"Shoe","SHOE",null,Map.of(),100000,1,now);
        cart.lockForCheckout(saga,now); cart=carts.save(cart); em.clear(); return cart;
    }
    String command(Cart cart,UUID message,String type,UUID owner) {
        return "{\"messageId\":\""+message+"\",\"schemaVersion\":1,\"type\":\""+type+"\",\"producer\":\"order\",\"sagaId\":\""+owner+"\",\"orderId\":\""+buyer+"\",\"operationId\":\""+owner+":cleanup\",\"occurredAt\":\"2026-12-05T10:00:00Z\",\"payload\":{\"cartId\":\""+cart.getId().value()+"\",\"buyerId\":\""+buyer+"\"}}";
    }
    @Test void ownerPersistsAndDuplicateOperationHasOneDurableReply() {
        var cart=locked(); assertThat(carts.findById(cart.getId()).orElseThrow().getCheckoutOwnerId()).isEqualTo(saga);
        handler.handle(saga.toString(),command(cart,saga,"CompleteCart",saga),"topic:0:1");
        handler.handle(saga.toString(),command(cart,buyer,"CompleteCart",saga),"topic:0:2"); em.flush(); em.clear();
        var stored=carts.findById(cart.getId()).orElseThrow(); assertThat(stored.getOrderId()).isEqualTo(OrderId.of(buyer));
        var rows=em.createQuery("select m from CheckoutMessageEntity m",CheckoutMessageEntity.class).getResultList();
        assertThat(rows).hasSize(1);
        assertThat(rows.getFirst().getFingerprint()).hasSize(64);
        assertThat(rows.getFirst().getReply()).contains("CartCompleted","\"producer\":\"cart\"","\"schemaVersion\":1");
    }
    @Test void wrongOwnerProducesRejectionWithoutChangingCart() {
        var cart=locked(); handler.handle(buyer.toString(),command(cart,buyer,"UnlockCart",buyer),"topic:0:3"); em.flush(); em.clear();
        assertThat(carts.findById(cart.getId()).orElseThrow().getCheckoutOwnerId()).isEqualTo(saga);
        assertThat(messages.byMessage(buyer).getReply()).contains("CartCommandRejected");
    }
    @Test void staleLeaseCannotMarkAcknowledgedAndRetryKeepsSameReply() {
        var cart=locked(); handler.handle(saga.toString(),command(cart,saga,"CompleteCart",saga),"topic:0:1");
        Instant at=Instant.now().plusSeconds(1);
        var first=messages.claim(at).getFirst(); assertThat(messages.claim(at.plusSeconds(1))).isEmpty();
        var reclaimed=messages.claim(at.plusSeconds(61)).getFirst(); assertThat(reclaimed.json()).isEqualTo(first.json());
        messages.finish(first,true,at.plusSeconds(62)); assertThat(messages.byMessage(saga).isSent()).isFalse();
        messages.finish(reclaimed,true,at.plusSeconds(62)); assertThat(messages.byMessage(saga).isSent()).isTrue();
    }
    @Test void rollbackDiscardsBusinessChangeAndInboxTogether() {
        var cart=locked();
        org.springframework.test.context.transaction.TestTransaction.flagForCommit();
        org.springframework.test.context.transaction.TestTransaction.end();
        var tx=new org.springframework.transaction.support.TransactionTemplate(transactionManager);
        try {
            assertThatThrownBy(() -> tx.executeWithoutResult(status -> {
                handler.handle(saga.toString(),command(cart,saga,"CompleteCart",saga),"topic:0:rollback");
                throw new IllegalStateException("crash before commit");
            })).isInstanceOf(IllegalStateException.class);
            tx.executeWithoutResult(status -> {
                em.clear();
                assertThat(messages.byMessage(saga)).isNull();
                assertThat(carts.findById(cart.getId()).orElseThrow().getStatus()).isEqualTo(com.abug.cart.domain.CartStatus.CHECKOUT_PENDING);
            });
        } finally {
            tx.executeWithoutResult(status -> carts.deleteById(cart.getId()));
            org.springframework.test.context.transaction.TestTransaction.start();
        }
    }
    @Test void invalidSchemaIsQuarantinedWithSourceIdentity() {
        handler.handle(saga.toString(),"{\"schemaVersion\":2}","topic:0:99"); em.flush();
        var row=em.createQuery("select m from CheckoutMessageEntity m",CheckoutMessageEntity.class).getSingleResult();
        assertThat(row.getOutcome()).isEqualTo("INVALID_ENVELOPE"); assertThat(row.getSourceIdentity()).isEqualTo("topic:0:99"); assertThat(row.getReply()).isNull();
    }
}
