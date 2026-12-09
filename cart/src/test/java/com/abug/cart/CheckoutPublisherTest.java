package com.abug.cart;

import com.abug.cart.infrastructure.messaging.CartCheckoutHandler;
import com.abug.cart.infrastructure.messaging.CartCheckoutKafka;
import com.abug.cart.infrastructure.persistence.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class)
class CheckoutPublisherTest {
    @Mock CartCheckoutHandler handler;
    @Mock CheckoutMessageStore store;
    @Mock KafkaTemplate<String,String> kafka;
    final UUID id=UUID.fromString("00000000-0000-0000-0000-000000000001");
    CheckoutMessageStore.Delivery delivery;
    CartCheckoutKafka publisher;
    @BeforeEach void setup() {
        delivery=new CheckoutMessageStore.Delivery(id,id,id,"{\"messageId\":\"stable-reply\"}");
        publisher=new CartCheckoutKafka(handler,store,kafka,"checkout.cart.events.v1");
        when(store.claim(any())).thenReturn(List.of(delivery));
    }
    @Test void brokerAcknowledgmentPrecedesDeliveredMark() {
        when(kafka.send("checkout.cart.events.v1",id.toString(),delivery.json())).thenReturn(CompletableFuture.completedFuture(null));
        publisher.publish();
        var order=inOrder(store,kafka); order.verify(store).claim(any());
        order.verify(kafka).send("checkout.cart.events.v1",id.toString(),delivery.json());
        order.verify(store).finish(eq(delivery),eq(true),any(Instant.class));
    }
    @Test void failedBrokerSendNeverMarksDelivered() {
        when(kafka.send(anyString(),anyString(),anyString())).thenReturn(CompletableFuture.failedFuture(new IllegalStateException("broker unavailable")));
        publisher.publish(); verify(store).finish(eq(delivery),eq(false),any());
    }
}
