package com.abug.order;

import com.abug.order.application.port.in.InternalOrderUseCase;
import com.abug.order.application.port.in.OrderQueryUseCase;
import com.abug.order.application.port.in.PlaceOrderUseCase;
import com.abug.order.application.port.in.UpdateOrderUseCase;
import com.abug.order.domain.model.Order;
import com.abug.order.domain.model.OrderAddress;
import com.abug.order.domain.model.OrderItem;
import com.abug.order.domain.valueobject.*;
import com.abug.order.infrastructure.configuration.CustomJwtDecoder;
import com.abug.order.infrastructure.configuration.SecurityConfig;
import com.abug.order.infrastructure.web.controller.AdminOrderController;
import com.abug.order.infrastructure.web.controller.InternalOrderController;
import com.abug.order.infrastructure.web.controller.OrderController;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {OrderController.class, AdminOrderController.class, InternalOrderController.class})
@Import(SecurityConfig.class)
class OrderControllerTest {
    @Autowired
    private MockMvc mvc;

    @MockitoBean private OrderQueryUseCase orderQueryUseCase;
    @MockitoBean private UpdateOrderUseCase updateOrderUseCase;
    @MockitoBean private PlaceOrderUseCase placeOrderUseCase;
    @MockitoBean private InternalOrderUseCase internalOrderUseCase;
    @MockitoBean private CustomJwtDecoder customJwtDecoder;

    private Order order;
    private UUID buyerId;

    @BeforeEach
    void setUp() {
        Instant now = Instant.parse("2026-12-05T10:00:00Z");
        buyerId = UUID.randomUUID();
        OrderItem item = OrderItem.create(ProductId.generate(), VariantId.generate(),
                "Running Shoe", "SHOE-M", null, Map.of("Size", "M"), 150_000L, 2, now);
        OrderAddress addr = OrderAddress.create("Nguyen Van A", "0901234567", "123 Le Loi",
                "Ben Nghe", "District 1", "HCM", "VN", now);
        order = Order.createFromSnapshot(UserId.of(buyerId), CartId.of(UUID.randomUUID()),
                "idem-1", "VND", List.of(item), addr, 0L, 30_000L, 0L, "VNPAY", null, now, 900);
    }

    @Test
    void buyerEndpoints_whenAuthenticated_shouldReturnOrdersAndCancel() throws Exception {
        var buyerJwt = jwt().jwt(j -> j.subject(buyerId.toString()));
        when(orderQueryUseCase.getMyOrders()).thenReturn(List.of(order));
        when(orderQueryUseCase.getOrderById(order.getId())).thenReturn(order);
        when(updateOrderUseCase.cancelOrder(eq(order.getId()), any())).thenAnswer(i -> {
            order.cancel("Changed mind", Instant.now());
            return order;
        });

        mvc.perform(get("/orders").with(buyerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(order.getId().value().toString()));

        mvc.perform(get("/orders/{id}", order.getId().value()).with(buyerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.total").value(330_000));

        mvc.perform(post("/orders/{id}/cancel", order.getId().value())
                        .with(buyerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Changed mind\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELED"));
    }

    @Test
    void adminEndpoints_whenNotAdmin_shouldReturn403() throws Exception {
        mvc.perform(get("/admin/orders").with(jwt().jwt(j -> j.subject(buyerId.toString()))))
                .andExpect(status().isForbidden());
        verifyNoInteractions(orderQueryUseCase);
    }

    @Test
    void adminEndpoints_whenAdmin_shouldReturnPage() throws Exception {
        when(orderQueryUseCase.listForAdmin(eq(null), any())).thenReturn(new PageImpl<>(List.of(order)));

        mvc.perform(get("/admin/orders").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].orderNumber").value(order.getOrderNumber().value()));
    }

    @Test
    void internalEndpoints_whenMissingAuthority_shouldReturn403() throws Exception {
        mvc.perform(post("/internal/orders/{id}/confirm", order.getId().value())
                        .with(jwt().jwt(j -> j.subject(buyerId.toString()))))
                .andExpect(status().isForbidden());
        verifyNoInteractions(internalOrderUseCase);
    }

    @Test
    void internalEndpoints_whenAuthorized_shouldConfirmAndRecordTransaction() throws Exception {
        var internalJwt = jwt().authorities(new SimpleGrantedAuthority("order:internal"));
        when(internalOrderUseCase.confirmOrder(order.getId())).thenReturn(order);
        when(internalOrderUseCase.recordTransaction(eq(order.getId()), any())).thenReturn(order);

        mvc.perform(post("/internal/orders/{id}/confirm", order.getId().value()).with(internalJwt))
                .andExpect(status().isOk());

        mvc.perform(post("/internal/orders/{id}/transactions", order.getId().value())
                        .with(internalJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paymentId\":\"" + UUID.randomUUID() + "\",\"transactionType\":\"CAPTURE\",\"amount\":330000,\"currencyCode\":\"VND\",\"referenceId\":\"txn_1\"}"))
                .andExpect(status().isOk());
    }
}
