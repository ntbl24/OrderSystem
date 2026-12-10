package com.abug.fulfillment;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.abug.fulfillment.application.usecase.StoreFulfillmentQueryService;
import com.abug.fulfillment.application.usecase.WebhookService;
import com.abug.fulfillment.common.exception.AppException;
import com.abug.fulfillment.common.exception.ErrorCode;
import com.abug.fulfillment.infrastructure.configuration.SecurityConfig;
import com.abug.fulfillment.infrastructure.web.controller.StoreFulfillmentController;
import com.abug.fulfillment.infrastructure.web.controller.WebhookController;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest({StoreFulfillmentController.class, WebhookController.class})
@Import(SecurityConfig.class)
class FulfillmentSecurityWebTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private JwtDecoder jwtDecoder;
    @MockitoBean private StoreFulfillmentQueryService storeFulfillmentQueryService;
    @MockitoBean private WebhookService webhookService;

    @Test
    void getStoreFulfillments_whenUnauthenticated_shouldReturn401() throws Exception {
        mockMvc.perform(get("/v1/store/orders/{orderId}/fulfillments", UUID.randomUUID()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(ErrorCode.UNAUTHENTICATED.getCode()));
    }

    @Test
    void getStoreFulfillments_whenOtherUser_shouldReturn403() throws Exception {
        UUID orderId = UUID.randomUUID();
        doThrow(new AppException(ErrorCode.UNAUTHORIZED))
                .when(storeFulfillmentQueryService).getOrderFulfillments(orderId);

        mockMvc.perform(get("/v1/store/orders/{orderId}/fulfillments", orderId)
                        .with(jwt()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(ErrorCode.UNAUTHORIZED.getCode()));
    }

    @Test
    void receiveWebhook_whenInvalidSignature_shouldReturn401() throws Exception {
        doThrow(new AppException(ErrorCode.WEBHOOK_SIGNATURE_INVALID))
                .when(webhookService).handleWebhook(any(), any(), any());

        mockMvc.perform(post("/v1/webhooks/manual")
                        .content("{\"event\":\"test\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(ErrorCode.WEBHOOK_SIGNATURE_INVALID.getCode()));
    }
}

