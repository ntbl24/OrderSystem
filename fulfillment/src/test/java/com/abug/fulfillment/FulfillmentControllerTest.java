package com.abug.fulfillment;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.abug.fulfillment.domain.OrderId;
import com.abug.fulfillment.common.exception.AppException;
import com.abug.fulfillment.common.exception.ErrorCode;
import com.abug.fulfillment.application.port.in.CreateFulfillmentUseCase;
import com.abug.fulfillment.application.port.in.FulfillmentCommandUseCase;
import com.abug.fulfillment.application.port.in.FulfillmentQueryUseCase;
import com.abug.fulfillment.application.port.in.UpdateFulfillmentUseCase;
import com.abug.fulfillment.domain.Fulfillment;
import com.abug.fulfillment.domain.FulfillmentId;
import com.abug.fulfillment.domain.TrackingNumber;
import com.abug.fulfillment.infrastructure.web.controller.FulfillmentController;
import com.abug.fulfillment.domain.UserId;
import com.abug.fulfillment.common.exception.GlobalExceptionHandler;

@ExtendWith(MockitoExtension.class)
class FulfillmentControllerTest {
    @Mock
    FulfillmentCommandUseCase commands;
    @Mock
    CreateFulfillmentUseCase creates;
    @Mock
    FulfillmentQueryUseCase queries;
    @Mock
    UpdateFulfillmentUseCase updates;

    MockMvc mvc;
    Fulfillment fulfillment;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(
                new FulfillmentController(commands, creates, queries, updates))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        fulfillment = Fulfillment.create(OrderId.of("order"), UserId.of("00000000-0000-0000-0000-000000000001"),
                TrackingNumber.of("TRACK"),
                "carrier", "standard", BigDecimal.ONE, "kg", new BigDecimal("6.50"), "created",
                null, null, "Origin address", "Origin", "State", "Country", "00000",
                "Destination address", "Destination", "State", "Country", "11111",
                null, null, null, false, false, null, null, null, null);
    }

    @Test
    void createFulfillment_whenRequestValid_returnsFulfillmentAndMapsCommand() throws Exception {
        when(creates.createFulfillment(any())).thenReturn(fulfillment);

        mvc.perform(post("/fulfillments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(validRequest()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(fulfillment.getId().toString()))
                .andExpect(jsonPath("$.data.orderId").value(OrderId.of("order").toString()))
                .andExpect(jsonPath("$.data.destinationCity").value("Destination"));

        verify(creates).createFulfillment(argThat(command ->
                command.orderId().equals(OrderId.of("order"))
                        && command.userId().equals(UserId.of("00000000-0000-0000-0000-000000000001"))
                        && command.carrier().equals("carrier")));
    }

    @Test
    void getFulfillmentById_whenFound_mapsResponseAndTypedIdentifier() throws Exception {
        when(queries.getFulfillmentById(fulfillment.getId())).thenReturn(fulfillment);

        mvc.perform(get("/fulfillments/{id}", fulfillment.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(fulfillment.getId().toString()))
                .andExpect(jsonPath("$.data.trackingNumber").value("TRACK"));

        verify(queries).getFulfillmentById(fulfillment.getId());
    }

    @Test
    void getFulfillmentById_whenMissing_returnsNotFound() throws Exception {
        when(queries.getFulfillmentById(FulfillmentId.of("missing")))
                .thenThrow(new AppException(ErrorCode.FULFILLMENT_NOT_FOUND));

        mvc.perform(get("/fulfillments/missing"))
                .andExpect(status().isNotFound());
    }

    private String validRequest() {
        return """
                {
                  "orderId":"order",
                  "userId":"00000000-0000-0000-0000-000000000001",
                  "trackingNumber":"TRACK",
                  "carrier":"carrier",
                  "serviceType":"standard",
                  "weight":1,
                  "weightUnit":"kg",
                  "originAddress":"Origin address",
                  "originCity":"Origin",
                  "originState":"State",
                  "originCountry":"Country",
                  "originPostalCode":"00000",
                  "destinationAddress":"Destination address",
                  "destinationCity":"Destination",
                  "destinationState":"State",
                  "destinationCountry":"Country",
                  "destinationPostalCode":"11111"
                }
                """;
    }
}
