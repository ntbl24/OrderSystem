package com.abug.fulfillment.application.port.in;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.abug.fulfillment.domain.OrderId;
import com.abug.fulfillment.domain.TrackingNumber;
import com.abug.fulfillment.domain.UserId;

public record FulfillmentCommand(
        OrderId orderId,
        UserId userId,
        TrackingNumber trackingNumber,
        String carrier,
        String serviceType,
        BigDecimal weight,
        String weightUnit,
        BigDecimal fulfillmentCost,
        String status,
        LocalDateTime estimatedDeliveryDate,
        LocalDateTime actualDeliveryDate,
        String originAddress,
        String originCity,
        String originState,
        String originCountry,
        String originPostalCode,
        String destinationAddress,
        String destinationCity,
        String destinationState,
        String destinationCountry,
        String destinationPostalCode,
        String notes,
        String labelUrl,
        String returnLabelUrl,
        boolean signatureRequired,
        boolean insuranceRequired,
        BigDecimal declaredValue,
        String customsInfo,
        String customsValue,
        String customsCurrency
) {}
