package com.abug.order;

import com.abug.order.application.port.in.CheckoutUseCase;
import com.abug.order.application.port.out.*;
import com.abug.order.application.usecase.CheckoutOrchestrator;
import com.abug.order.domain.ReservationStatus;
import com.abug.order.domain.valueobject.OrderId;
import com.abug.order.domain.valueobject.UserId;
import com.abug.order.infrastructure.persistence.CheckoutInboxProcessor;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.ObjectMapper;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Real Order DB + wire contract test. Participants and provider are NOT running in this test. */
@SpringBootTest(properties={"app.checkout.enabled=false","app.workers.enabled=false"})
class CheckoutFlowTest {
    @Autowired CheckoutOrchestrator service;
    @Autowired CheckoutStore store;
    @Autowired CheckoutInboxProcessor inbox;
    @Autowired OrderRepository orders;
    @Autowired ObjectMapper json;
    @MockitoBean CheckoutCartPort carts;
    @MockitoBean CurrentUserPort user;
    private final UUID buyer=UUID.fromString("00000000-0000-0000-0000-000000000001");
    private final UUID cart=UUID.fromString("00000000-0000-0000-0000-000000000002");
    private final UUID variant=UUID.fromString("00000000-0000-0000-0000-000000000005");
    @Test void checkout_shouldCheckpointEveryReplyAndSettleOnlyAfterConfirmedCapture() {
        when(user.currentUserId()).thenReturn(UserId.of(buyer));
        var snapshot=new CheckoutCartPort.CartSnapshot(cart,buyer,"VND","CHECKOUT_PENDING",100000,0,0,0,2L,
                List.of(new CheckoutCartPort.Item(UUID.fromString("00000000-0000-0000-0000-000000000006"),
                        UUID.fromString("00000000-0000-0000-0000-000000000007"),variant,"Running Shoe","SHOE-M",null,Map.of(),100000,1)),
                List.of(new CheckoutCartPort.Address("Buyer","0901234567","123 Street",null,null,"HCM","VN","SHIPPING")));
        when(carts.lock(any(),eq(UserId.of(buyer)),eq(com.abug.order.domain.valueobject.CartId.of(cart)),eq(1L),eq(100000L),eq("VND")))
                .thenReturn(new CheckoutCartPort.LockedCart(true,"ACCEPTED",snapshot));
        var started=service.checkout("flow-checkout-key",new CheckoutUseCase.Command(com.abug.order.domain.valueobject.CartId.of(cart),1L,100000,"VND","vnpay",null));
        var claim=store.claim(Instant.now().plusSeconds(1)).orElseThrow();service.advance(claim);
        var s=store.find(started.checkoutId()).orElseThrow();
        assertThat(s.getStep().name()).isEqualTo("RESERVE");
        assertThat(orders.findById(OrderId.of(s.getOrderId())).orElseThrow().getReservationStatus()).isEqualTo(ReservationStatus.NOT_RESERVED);
        var reservation=UUID.fromString("00000000-0000-0000-0000-000000000008");
        reply(s,"inventory","InventoryReserved",Map.of("referenceId",s.getOrderId().toString(),"reservations",List.of(Map.of("id",reservation,"quantity",1))));
        s=store.find(s.getId()).orElseThrow();assertThat(s.getStep().name()).isEqualTo("CREATE_PAYMENT");
        UUID payment=UUID.fromString("00000000-0000-0000-0000-000000000009");
        reply(s,"payment","PaymentInitiated",Map.of("paymentId",payment,"attemptId",reservation,"checkoutUrl","https://sandbox.vnpayment.vn/action","expiresAt",s.getDeadline()));
        s=store.find(s.getId()).orElseThrow();reply(s,"cart","CartCompleted",Map.of("cartId",cart));
        s=store.find(s.getId()).orElseThrow();assertThat(s.getStep().name()).isEqualTo("AWAIT_PAYMENT");
        var before=orders.findById(OrderId.of(s.getOrderId())).orElseThrow();
        assertThat(before.getStatus().name()).isEqualTo("PENDING");assertThat(before.capturedAmount()).isZero();
        Map<String,Object> capture=Map.of("paymentId",payment,"transactionId",UUID.fromString("00000000-0000-0000-0000-000000000010"),"amount",100000,"currencyCode","VND");
        reply(s,"payment","PaymentCaptured",capture);
        // A new-envelope duplicate must not add another capture or re-fulfill.
        reply(s,"payment","PaymentCaptured",capture);
        s=store.find(s.getId()).orElseThrow();assertThat(s.getStep().name()).isEqualTo("FULFILL");
        reply(s,"inventory","InventoryFulfilled",Map.of("referenceId",s.getOrderId().toString()));
        var finished=service.get(s.getId());
        assertThat(finished.orderStatus()).isEqualTo("CONFIRMED");assertThat(finished.paymentStatus()).isEqualTo("PAID");
        assertThat(finished.step()).isEqualTo("FINISHED");
        var order=orders.findById(OrderId.of(s.getOrderId())).orElseThrow();
        assertThat(order.getTransactions()).hasSize(1);assertThat(order.capturedAmount()).isEqualTo(100000);
        assertThat(order.getReservationStatus()).isEqualTo(ReservationStatus.CONSUMED);
    }
    private void reply(com.abug.order.domain.model.CheckoutSaga saga,String producer,String type,Map<String,Object> payload) {
        var e=new LinkedHashMap<String,Object>();e.put("messageId",UUID.randomUUID());e.put("schemaVersion",1);e.put("producer",producer);
        e.put("type",type);e.put("sagaId",saga.getId());e.put("orderId",saga.getOrderId());e.put("operationId",saga.getOperationId());
        e.put("occurredAt",Instant.now());e.put("payload",payload);inbox.accept(json.writeValueAsString(e),producer);
    }
}
