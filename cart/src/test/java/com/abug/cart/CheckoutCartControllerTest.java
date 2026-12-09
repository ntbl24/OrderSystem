package com.abug.cart;

import com.abug.cart.application.usecase.CheckoutCartService;
import com.abug.cart.domain.model.Cart;
import com.abug.cart.domain.valueobject.UserId;
import com.abug.cart.infrastructure.configuration.*;
import com.abug.cart.infrastructure.web.controller.CheckoutCartController;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import java.time.Instant;
import java.util.UUID;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers=CheckoutCartController.class,properties="app.checkout.enabled=true")
@Import(SecurityConfig.class)
class CheckoutCartControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean CheckoutCartService checkout;
    @MockitoBean CustomJwtDecoder decoder;
    final UUID id=UUID.fromString("00000000-0000-0000-0000-000000000001");
    String request() { return "{\"checkoutId\":\""+id+"\",\"buyerId\":\""+id+"\",\"expectedVersion\":0,\"expectedTotal\":100000,\"currencyCode\":\"VND\"}"; }
    @Test void priceChangedReturnsSuccessfulEnvelopeWithExplicitNegativeAcceptance() throws Exception {
        var cart=Cart.createForUser(UserId.of(id),"VND",Instant.parse("2026-12-06T10:00:00Z"));
        when(checkout.lock(id,id,id,0L,100000,"VND")).thenReturn(new CheckoutCartService.LockResult(false,"PRICE_CHANGED",cart));
        mvc.perform(post("/internal/carts/{id}/checkout-lock",id).with(jwt().authorities(new SimpleGrantedAuthority("cart:internal")))
                .contentType(MediaType.APPLICATION_JSON).content(request()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accepted").value(false)).andExpect(jsonPath("$.data.code").value("PRICE_CHANGED"))
                .andExpect(jsonPath("$.data.cart.currencyCode").value("VND"));
    }
    @Test void buyerAuthorityCannotInvokeInternalCheckoutLock() throws Exception {
        mvc.perform(post("/internal/carts/{id}/checkout-lock",id).with(jwt()).contentType(MediaType.APPLICATION_JSON).content(request()))
                .andExpect(status().isForbidden()); verifyNoInteractions(checkout);
    }
    @Test void missingAuthenticationIsRejected() throws Exception {
        mvc.perform(post("/internal/carts/{id}/checkout-lock",id).contentType(MediaType.APPLICATION_JSON).content(request()))
                .andExpect(status().isUnauthorized()); verifyNoInteractions(checkout);
    }
    @Test void missingVersionRejectedBeforeUseCase() throws Exception {
        mvc.perform(post("/internal/carts/{id}/checkout-lock",id).with(jwt().authorities(new SimpleGrantedAuthority("cart:internal")))
                .contentType(MediaType.APPLICATION_JSON).content(request().replace("\"expectedVersion\":0,","")))
                .andExpect(status().isBadRequest()); verifyNoInteractions(checkout);
    }
}
