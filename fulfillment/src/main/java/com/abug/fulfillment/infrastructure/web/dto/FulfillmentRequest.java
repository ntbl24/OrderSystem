package com.abug.fulfillment.infrastructure.web.dto;

import com.abug.fulfillment.application.port.in.FulfillmentCommand;
import com.abug.fulfillment.domain.OrderId;
import com.abug.fulfillment.domain.TrackingNumber;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.abug.fulfillment.domain.UserId;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

@Data 
public class FulfillmentRequest {
    private String id;
    
    @NotBlank(message = "Order ID is required")
    private String orderId;
    
    @NotBlank(message = "User ID is required")
    private String userId;
    
    private String trackingNumber;
    
    @NotBlank(message = "Carrier is required")
    private String carrier;
    
    @NotBlank(message = "Service type is required")
    private String serviceType;
    
    @NotNull(message = "Weight is required")
    @Positive(message = "Weight must be greater than zero")
    private BigDecimal weight;
    
    @NotBlank(message = "Weight unit is required")
    private String weightUnit;
    
    private BigDecimal fulfillmentCost;
    private String status;
    private LocalDateTime estimatedDeliveryDate;
    private LocalDateTime actualDeliveryDate;
    
    @NotBlank(message = "Origin address is required")
    private String originAddress;
    
    @NotBlank(message = "Origin city is required")
    private String originCity;
    
    @NotBlank(message = "Origin state is required")
    private String originState;
    
    @NotBlank(message = "Origin country is required")
    private String originCountry;
    
    @NotBlank(message = "Origin postal code is required")
    private String originPostalCode;
    
    @NotBlank(message = "Destination address is required")
    private String destinationAddress;
    
    @NotBlank(message = "Destination city is required")
    private String destinationCity;
    
    @NotBlank(message = "Destination state is required")
    private String destinationState;
    
    @NotBlank(message = "Destination country is required")
    private String destinationCountry;
    
    @NotBlank(message = "Destination postal code is required")
    private String destinationPostalCode;
    
    private String notes;
    private String labelUrl;
    private String returnLabelUrl;
    private boolean signatureRequired;
    private boolean insuranceRequired;
    private BigDecimal declaredValue;
    private String customsInfo;
    private String customsValue;
    private String customsCurrency;
    public FulfillmentCommand toCommand() {
        return new FulfillmentCommand(OrderId.of(orderId), UserId.of(userId),
        TrackingNumber.of(trackingNumber), 
        carrier, serviceType, weight, 
        weightUnit, fulfillmentCost, status, 
        estimatedDeliveryDate, actualDeliveryDate, 
        originAddress, originCity, originState, 
        originCountry, originPostalCode, 
        destinationAddress, destinationCity, 
        destinationState, destinationCountry, 
        destinationPostalCode, notes, labelUrl, 
        returnLabelUrl, signatureRequired, insuranceRequired, 
        declaredValue, customsInfo, customsValue, 
        customsCurrency);
    }
}
