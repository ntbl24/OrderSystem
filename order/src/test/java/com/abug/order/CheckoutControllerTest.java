package com.abug.order;

import com.abug.order.application.port.in.CheckoutUseCase;
import com.abug.order.infrastructure.configuration.*;
import com.abug.order.infrastructure.web.controller.CheckoutController;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers=CheckoutController.class,properties="app.checkout.enabled=true")
@Import(SecurityConfig.class)
class CheckoutControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean CheckoutUseCase checkout;
    @MockitoBean CustomJwtDecoder decoder;
    private final UUID id=UUID.fromString("00000000-0000-0000-0000-000000000001");
    @Test void unauthenticatedCheckout_shouldRejectBeforeUseCase() throws Exception {
        mvc.perform(post("/checkout").contentType("application/json").content("{}"))
                .andExpect(status().isUnauthorized());verifyNoInteractions(checkout);
    }
    @Test void acceptedCheckout_shouldReturn202AndPollingIdentity() throws Exception {
        when(checkout.checkout(eq("checkout-key"),any())).thenReturn(new CheckoutUseCase.View(id,null,null,"RUNNING","LOCK_CART",null,null,null,null,null));
        mvc.perform(post("/checkout").with(jwt().jwt(j->j.subject(id.toString())))
                .header("Idempotency-Key","checkout-key").contentType("application/json")
                .content("{\"cartId\":\""+id+"\",\"expectedVersion\":1,\"expectedTotal\":100000,\"currencyCode\":\"VND\",\"provider\":\"vnpay\"}"))
                .andExpect(status().isAccepted()).andExpect(jsonPath("$.data.checkoutId").value(id.toString()))
                .andExpect(jsonPath("$.data.step").value("LOCK_CART"));
    }
    @Test void checkoutWithoutIdempotencyKey_shouldRejectBeforeUseCase() throws Exception {
        mvc.perform(post("/checkout").with(jwt()).contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest());verifyNoInteractions(checkout);
    }
}
