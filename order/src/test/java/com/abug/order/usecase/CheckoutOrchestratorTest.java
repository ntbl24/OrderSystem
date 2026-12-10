package com.abug.order.usecase;

import com.abug.order.application.port.in.CheckoutUseCase.*;
import com.abug.order.application.port.in.PlaceOrderUseCase;
import com.abug.order.application.port.out.*;
import com.abug.order.application.usecase.CheckoutOrchestrator;
import com.abug.order.common.exception.*;
import com.abug.order.domain.model.*;
import com.abug.order.domain.model.CheckoutSaga.*;
import com.abug.order.domain.valueobject.*;
import java.time.*;
import java.util.*;
import java.util.function.Function;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class CheckoutOrchestratorTest {
    private final CheckoutStore store=mock(CheckoutStore.class);
    private final CheckoutCartPort carts=mock(CheckoutCartPort.class);
    private final CheckoutMessages messages=mock(CheckoutMessages.class);
    private final CurrentUserPort user=mock(CurrentUserPort.class);
    private final OrderRepository orders=mock(OrderRepository.class);
    private final PlaceOrderUseCase placement=mock(PlaceOrderUseCase.class);
    private final Instant now=Instant.parse("2026-12-08T10:00:00Z");
    private final UUID buyer=UUID.fromString("00000000-0000-0000-0000-000000000001");
    private final UUID cart=UUID.fromString("00000000-0000-0000-0000-000000000002");
    private final UUID payment=UUID.fromString("00000000-0000-0000-0000-000000000004");
    private final tools.jackson.databind.ObjectMapper json=JsonMapper.builder().build();
    private CheckoutOrchestrator service;
    @BeforeEach void setup() {
        service=new CheckoutOrchestrator(store,carts,messages,user,orders,placement,json,Clock.fixed(now,ZoneOffset.UTC));
        when(user.currentUserId()).thenReturn(UserId.of(buyer));
    }
    private Command command() {return new Command(CartId.of(cart),1L,100000,"VND","vnpay",null);}
    private CheckoutSaga saga() {return CheckoutSaga.start(buyer,cart,"checkout-key","fingerprint",1,100000,"VND","vnpay",null,now);}
    private void locked(CheckoutSaga s) {
        when(store.locked(eq(s.getId()),any())).thenAnswer(i -> ((Function<CheckoutSaga,Object>)i.getArgument(1)).apply(s));
    }
    @Test void start_shouldPersistIntentWithoutBlockingOnRemoteServices() {
        var view=service.checkout("checkout-key",command());
        assertThat(view.step()).isEqualTo("LOCK_CART");assertThat(view.orderId()).isNull();
        verify(store).create(any());verifyNoInteractions(carts,messages,placement);
    }
    @Test void start_shouldRejectUnsupportedProviderBeforePersisting() {
        assertThatThrownBy(() -> service.checkout("checkout-key",new Command(CartId.of(cart),1L,100000,"VND","cash",null)))
                .isInstanceOfSatisfying(AppException.class,e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT));
        verifyNoInteractions(store,carts,messages);
    }
    @Test void get_shouldHideAnotherBuyerCheckout() {
        var s=saga();when(store.find(s.getId())).thenReturn(Optional.of(s));
        when(user.currentUserId()).thenReturn(UserId.of(UUID.fromString("00000000-0000-0000-0000-000000000099")));
        assertThatThrownBy(() -> service.get(s.getId())).isInstanceOfSatisfying(AppException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND));
        verifyNoInteractions(orders);
    }
    @Test void replay_shouldRejectChangedRequest() {
        var s=saga();when(store.findByKey("checkout-key")).thenReturn(Optional.of(s));
        assertThatThrownBy(() -> service.checkout("checkout-key",command())).isInstanceOfSatisfying(AppException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.IDEMPOTENCY_CONFLICT));
        verify(store,never()).create(any());
    }
    @Test void staleReply_shouldNotAdvanceAnotherOperation() {
        var s=saga();locked(s);
        service.receive(s.getId(),null,"CartCompleted","old-operation",json.createObjectNode());
        assertThat(s.getStep()).isEqualTo(Step.LOCK_CART);verifyNoInteractions(messages,orders);
    }
    @Test void uncertainProviderStatus_shouldNotReleaseInventory() {
        var s=saga();UUID order=UUID.fromString("00000000-0000-0000-0000-000000000003");
        s.orderCreated(order,now.plusSeconds(900),now);s.reserved("[]",now);s.initiated(payment,"https://sandbox.vnpayment.vn",now);
        s.cartCompleted(now);s.requestCancel(now);locked(s);
        var p=json.createObjectNode().put("paymentId",payment.toString()).put("currencyCode","VND").put("capturedAmount",0).put("status","UNKNOWN");
        String previous=s.getOperationId();service.receive(s.getId(),order,"PaymentStatusObserved",previous,p);
        assertThat(s.getStep()).isEqualTo(Step.RECHECK);assertThat(s.getOperationId()).isNotEqualTo(previous);
        verifyNoInteractions(messages,orders);
    }
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings={"UNKNOWN","PENDING","REFUNDED"})
    void uncertainCancellation_shouldRecheckWithoutReleasingInventory(String status) {
        var s=saga();UUID order=UUID.fromString("00000000-0000-0000-0000-000000000003");
        s.orderCreated(order,now.plusSeconds(900),now);s.reserved("[]",now);
        s.initiated(payment,"https://sandbox.vnpayment.vn",now);s.move(Step.CANCEL_PAYMENT,now);locked(s);
        var p=json.createObjectNode().put("paymentId",payment.toString()).put("currencyCode","VND").put("capturedAmount",0).put("status",status);
        service.receive(s.getId(),order,"PaymentCancellationObserved",s.getOperationId(),p);
        assertThat(s.getStep()).isEqualTo(Step.RECHECK);
        assertThat(s.isHeld()).isTrue();verifyNoInteractions(messages,orders);
    }
    @Test void canceledCartLockResponse_shouldUnlockWithoutCreatingOrder() {
        var s=saga();var claim=new CheckoutStore.Claim(s.getId(),UUID.fromString("00000000-0000-0000-0000-000000000009"),s);
        when(carts.lock(any(),any(),any(),anyLong(),anyLong(),anyString())).thenAnswer(i -> {
            s.requestCancel(now);return new CheckoutCartPort.LockedCart(true,"ACCEPTED",null);
        });
        when(store.fenced(eq(claim),any())).thenAnswer(i -> {
            ((Function<CheckoutSaga,Void>)i.getArgument(1)).apply(s);return true;
        });
        service.advance(claim);
        assertThat(s.getStep()).isEqualTo(Step.UNLOCK_CART);
        verify(messages).command(eq(s),eq("cart"),eq("UnlockCart"),any());verifyNoInteractions(placement,orders);
    }
    @Test void cancellationAfterPaymentIntent_shouldResolveInitiationInsteadOfReleasingHold() {
        var s=saga();UUID orderId=UUID.fromString("00000000-0000-0000-0000-000000000003");
        s.orderCreated(orderId,now.plusSeconds(900),now);s.reserved("[]",now);s.paymentRequested();s.requestCancel(now);
        var claim=new CheckoutStore.Claim(s.getId(),cart,s);
        when(store.fenced(eq(claim),any())).thenAnswer(i -> {
            ((Function<CheckoutSaga,Void>)i.getArgument(1)).apply(s);return true;
        });
        var order=mock(Order.class);when(orders.lockById(OrderId.of(orderId))).thenReturn(Optional.of(order));
        when(order.getTotal()).thenReturn(100000L);when(order.getCurrencyCode()).thenReturn("VND");
        service.advance(claim);
        assertThat(s.getStep()).isEqualTo(Step.CREATE_PAYMENT);assertThat(s.isHeld()).isTrue();
        verify(messages).command(eq(s),eq("payment"),eq("CreatePayment"),any());
        verify(messages,never()).command(any(),eq("inventory"),eq("ReleaseInventory"),any());
    }
    @Test void expiryWithWrongReference_shouldRejectBeforeCancellation() {
        var s=saga();UUID order=UUID.fromString("00000000-0000-0000-0000-000000000003");
        s.orderCreated(order,now.plusSeconds(900),now);locked(s);
        assertThatThrownBy(() -> service.receive(s.getId(),order,"InventoryReservationExpired",s.getOperationId(),
                json.createObjectNode().put("referenceId",cart.toString()))).isInstanceOf(IllegalArgumentException.class);
        assertThat(s.isCancelRequested()).isFalse();verifyNoInteractions(messages,orders);
    }
    @Test void replyWithWrongOrder_shouldRejectBeforeMutation() {
        var s=saga();locked(s);
        assertThatThrownBy(() -> service.receive(s.getId(),payment,"CartCompleted",s.getOperationId(),json.createObjectNode()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(s.getStep()).isEqualTo(Step.LOCK_CART);
    }
}
