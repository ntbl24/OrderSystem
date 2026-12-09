package com.abug.cart;

import com.abug.cart.application.port.in.CartUseCase;
import com.abug.cart.application.port.in.InternalCartUseCase;
import com.abug.cart.infrastructure.configuration.SecurityConfig;
import com.abug.cart.domain.model.Cart;
import com.abug.cart.domain.model.CartItem;
import com.abug.cart.domain.valueobject.OrderId;
import com.abug.cart.domain.valueobject.ProductId;
import com.abug.cart.domain.valueobject.UserId;
import com.abug.cart.domain.valueobject.VariantId;
import com.abug.cart.infrastructure.configuration.CustomJwtDecoder;
import com.abug.cart.infrastructure.web.controller.CartController;
import com.abug.cart.infrastructure.web.controller.InternalCartController;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {CartController.class, InternalCartController.class})
@Import(SecurityConfig.class)
class CartControllerTest {
    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private CartUseCase cartUseCase;

    @MockitoBean
    private InternalCartUseCase internalCartUseCase;

    @MockitoBean
    private CustomJwtDecoder customJwtDecoder;

    private Cart cart;
    private VariantId variantId;
    private CartItem item;

    @BeforeEach
    void setUp() {
        Instant now = Instant.parse("2026-12-05T10:00:00Z");
        cart = Cart.createForUser(UserId.generate(), "VND", now.plusSeconds(3600));
        variantId = VariantId.generate();
        item = cart.addItem(ProductId.generate(), variantId, "Running Shoe", "SHOE-M", null, Map.of("Size", "M"), 150_000L, 2, now);
    }

    @Test
    void createCart_whenAuthenticated_shouldReturn201AndCartResponse() throws Exception {
        when(cartUseCase.createCart(any())).thenReturn(cart);

        mvc.perform(post("/carts")
                        .with(jwt().jwt(j -> j.subject(cart.getUserId().toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currencyCode\":\"VND\",\"items\":[{\"variantId\":\"" + variantId + "\",\"quantity\":2}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(cart.getId().value().toString()))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.total").value(300_000));
    }

    @Test
    void addItem_whenInvalidQuantity_shouldReturn400WithoutCallingUseCase() throws Exception {
        mvc.perform(post("/carts/{id}/items", cart.getId().value())
                        .with(jwt().jwt(j -> j.subject(cart.getUserId().toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"variantId\":\"" + variantId + "\",\"quantity\":0}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(cartUseCase);
    }

    @Test
    void buyerEndpoints_whenValid_shouldRouteCorrectly() throws Exception {
        UUID cartId = cart.getId().value();
        UUID itemId = item.getId().value();
        when(cartUseCase.getActiveCart()).thenReturn(cart);
        when(cartUseCase.getCart(cart.getId())).thenReturn(cart);
        when(cartUseCase.updateItemQuantity(eq(cart.getId()), eq(item.getId()), eq(3))).thenReturn(cart);
        when(cartUseCase.removeItem(cart.getId(), item.getId())).thenReturn(cart);
        when(cartUseCase.clearCart(cart.getId())).thenReturn(cart);
        when(cartUseCase.setAddress(eq(cart.getId()), any())).thenReturn(cart);

        var buyerJwt = jwt().jwt(j -> j.subject(cart.getUserId().toString()));
        mvc.perform(get("/carts/active").with(buyerJwt)).andExpect(status().isOk());
        mvc.perform(get("/carts/{id}", cartId).with(buyerJwt)).andExpect(status().isOk());
        mvc.perform(patch("/carts/{id}/items/{itemId}", cartId, itemId)
                        .with(buyerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":3}"))
                .andExpect(status().isOk());
        mvc.perform(delete("/carts/{id}/items/{itemId}", cartId, itemId).with(buyerJwt)).andExpect(status().isOk());
        mvc.perform(delete("/carts/{id}/items", cartId).with(buyerJwt)).andExpect(status().isOk());
        mvc.perform(put("/carts/{id}/address", cartId)
                        .with(buyerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recipientName\":\"A\",\"phone\":\"0901234567\",\"addressLine\":\"123 Le Loi\",\"province\":\"HCM\",\"countryCode\":\"VN\",\"addressType\":\"SHIPPING\"}"))
                .andExpect(status().isOk());
        mvc.perform(delete("/carts/{id}", cartId).with(buyerJwt)).andExpect(status().isOk());

        verify(cartUseCase).deleteCart(cart.getId());
    }

    @Test
    void internalEndpoints_whenMissingInternalAuthority_shouldReturn403() throws Exception {
        mvc.perform(post("/internal/carts/{id}/lock", cart.getId().value())
                        .with(jwt().jwt(j -> j.subject(cart.getUserId().toString()))))
                .andExpect(status().isForbidden());

        verifyNoInteractions(internalCartUseCase);
    }

    @Test
    void internalEndpoints_whenHasInternalAuthority_shouldSucceed() throws Exception {
        UUID cartId = cart.getId().value();
        UUID orderId = UUID.randomUUID();
        when(internalCartUseCase.lockForCheckout(cart.getId())).thenReturn(cart);
        when(internalCartUseCase.unlockFromCheckout(cart.getId())).thenReturn(cart);
        when(internalCartUseCase.completeCheckout(cart.getId(), OrderId.of(orderId))).thenReturn(cart);

        var internalJwt = jwt().authorities(new SimpleGrantedAuthority("cart:internal"));
        mvc.perform(post("/internal/carts/{id}/lock", cartId).with(internalJwt)).andExpect(status().isOk());
        mvc.perform(post("/internal/carts/{id}/unlock", cartId).with(internalJwt)).andExpect(status().isOk());
        mvc.perform(post("/internal/carts/{id}/complete", cartId)
                        .with(internalJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":\"" + orderId + "\"}"))
                .andExpect(status().isOk());
    }
}
