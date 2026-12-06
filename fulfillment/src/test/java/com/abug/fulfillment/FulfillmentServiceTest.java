package com.abug.fulfillment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.abug.fulfillment.common.exception.AppException;
import com.abug.fulfillment.common.exception.ErrorCode;
import com.abug.fulfillment.application.port.out.FulfillmentRepository;
import com.abug.fulfillment.application.usecase.CreateFulfillmentService;
import com.abug.fulfillment.application.usecase.FulfillmentCommandService;
import com.abug.fulfillment.application.usecase.FulfillmentQueryService;
import com.abug.fulfillment.application.usecase.UpdateFulfillmentService;
import com.abug.fulfillment.domain.Fulfillment;
import com.abug.fulfillment.domain.FulfillmentId;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentRequest;

@ExtendWith(MockitoExtension.class)
class FulfillmentServiceTest {
    @Mock
    FulfillmentRepository fulfillments;

    @InjectMocks
    FulfillmentCommandService commands;

    CreateFulfillmentService creates;
    UpdateFulfillmentService updates;
    FulfillmentQueryService queries;

    @BeforeEach
    void setUp() {
        creates = new CreateFulfillmentService(fulfillments);
        updates = new UpdateFulfillmentService(fulfillments);
        queries = new FulfillmentQueryService(fulfillments);
    }

    @Test
    void createFulfillment_whenRequestHasClientIdAndStatus_generatesIdAndForcesCreatedStatus() {
        FulfillmentRequest request = request();
        request.setId("client-id");
        request.setStatus("delivered");
        when(fulfillments.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Fulfillment created = creates.createFulfillment(request.toCommand());

        assertThat(created.getId()).isNotNull();
        assertThat(created.getStatus()).isEqualTo("created");
        assertThat(created.getOrderId().toString()).isEqualTo(
                com.abug.fulfillment.domain.OrderId.of("order").toString());
        assertThat(created.getUserId().toString()).isEqualTo("00000000-0000-0000-0000-000000000001");
        assertThat(created.getTrackingNumber().toString()).isEqualTo("TRACK");
        assertThat(created.getDestinationCity()).isEqualTo("Destination");
        verify(fulfillments).save(created);
    }

    @Test
    void calculateFulfillmentCost_whenInsuranceSelected_appliesServiceRateWithoutSaving() {
        FulfillmentRequest request = request();
        request.setServiceType("express");
        request.setWeight(new BigDecimal("2"));
        request.setInsuranceRequired(true);
        request.setDeclaredValue(new BigDecimal("100"));

        Fulfillment calculated = commands.calculateFulfillmentCost(request.toCommand());

        assertThat(calculated.getFulfillmentCost()).isEqualByComparingTo("14.00");
        assertThat(calculated.getId()).isNotNull();
        verify(fulfillments, never()).save(any());
    }

    @Test
    void calculateFulfillmentCost_whenWeightMissing_usesLegacyDefaultWeight() {
        FulfillmentRequest request = request();
        request.setWeight(null);

        assertThat(commands.calculateFulfillmentCost(request.toCommand()).getFulfillmentCost())
                .isEqualByComparingTo("6.50");
    }

    @Test
    void updateFulfillment_whenRequestHasDifferentId_preservesStoredIdentity() {
        Fulfillment stored = savedFulfillment();
        when(fulfillments.findById(stored.getId())).thenReturn(Optional.of(stored));
        FulfillmentRequest request = request();
        request.setId("untrusted");
        request.setCarrier("updated carrier");

        Fulfillment updated = updates.updateFulfillment(stored.getId(), request.toCommand());

        assertThat(updated.getId()).isEqualTo(stored.getId());
        assertThat(updated.getCarrier()).isEqualTo("updated carrier");
        verify(fulfillments).save(stored);
    }

    @Test
    void generateFulfillmentLabel_whenFulfillmentExists_persistsLabelAndStatus() {
        Fulfillment stored = savedFulfillment();
        when(fulfillments.findById(stored.getId())).thenReturn(Optional.of(stored));

        Fulfillment response = commands.generateFulfillmentLabel(stored.getId());

        assertThat(response.getLabelUrl()).isEqualTo("https://fulfillment-carrier.com/labels/TRACK");
        assertThat(response.getStatus()).isEqualTo("label_generated");
        verify(fulfillments).save(stored);
    }

    @Test
    void updateTrackingInfo_whenDelivered_recordsTrackingAndDeliveryTime() {
        Fulfillment stored = savedFulfillment();
        when(fulfillments.findById(stored.getId())).thenReturn(Optional.of(stored));

        Fulfillment updated = updates.updateTrackingInfo(stored.getId(), "NEW", "delivered");

        assertThat(updated.getTrackingNumber().toString()).isEqualTo("NEW");
        assertThat(updated.getStatus()).isEqualTo("delivered");
        assertThat(updated.getActualDeliveryDate()).isNotNull();
        verify(fulfillments).save(stored);
    }

    @Test
    void updateFulfillmentStatus_whenMissing_throwsApplicationErrorWithoutSaving() {
        FulfillmentId id = FulfillmentId.of("missing");
        when(fulfillments.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> updates.updateFulfillmentStatus(id, "delivered"))
                .isInstanceOfSatisfying(AppException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.FULFILLMENT_NOT_FOUND));
        assertThatThrownBy(() -> queries.getFulfillmentById(id))
                .isInstanceOf(AppException.class);
        verify(fulfillments, never()).save(any());
    }

    private FulfillmentRequest request() {
        FulfillmentRequest request = new FulfillmentRequest();
        request.setOrderId("order");
        request.setUserId("00000000-0000-0000-0000-000000000001");
        request.setTrackingNumber("TRACK");
        request.setCarrier("carrier");
        request.setServiceType("standard");
        request.setWeight(BigDecimal.ONE);
        request.setWeightUnit("kg");
        request.setOriginAddress("Origin address");
        request.setOriginCity("Origin");
        request.setOriginState("State");
        request.setOriginCountry("Country");
        request.setOriginPostalCode("00000");
        request.setDestinationAddress("Destination address");
        request.setDestinationCity("Destination");
        request.setDestinationState("State");
        request.setDestinationCountry("Country");
        request.setDestinationPostalCode("11111");
        return request;
    }

    private Fulfillment savedFulfillment() {
        when(fulfillments.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        Fulfillment fulfillment = creates.createFulfillment(request().toCommand());
        clearInvocations(fulfillments);
        return fulfillment;
    }
}
