package com.abug.fulfillment.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;


public class Fulfillment {
    private FulfillmentId id;
    private Long version;
    private OrderId orderId;
    private UserId userId;
    private TrackingNumber trackingNumber;
    private String carrier;
    private String serviceType;
    private BigDecimal weight;
    private String weightUnit;
    private BigDecimal fulfillmentCost;
    private String status;
    private LocalDateTime estimatedDeliveryDate;
    private LocalDateTime actualDeliveryDate;
    private String originAddress;
    private String originCity;
    private String originState;
    private String originCountry;
    private String originPostalCode;
    private String destinationAddress;
    private String destinationCity;
    private String destinationState;
    private String destinationCountry;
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
    private boolean deleted;

    public FulfillmentId getId() { return id; }
    public Long getVersion() { return version; }
    public OrderId getOrderId() { return orderId; }
    public UserId getUserId() { return userId; }
    public TrackingNumber getTrackingNumber() { return trackingNumber; }
    public String getCarrier() { return carrier; }
    public String getServiceType() { return serviceType; }
    public BigDecimal getWeight() { return weight; }
    public String getWeightUnit() { return weightUnit; }
    public BigDecimal getFulfillmentCost() { return fulfillmentCost; }
    public String getStatus() { return status; }
    public LocalDateTime getEstimatedDeliveryDate() { return estimatedDeliveryDate; }
    public LocalDateTime getActualDeliveryDate() { return actualDeliveryDate; }
    public String getOriginAddress() { return originAddress; }
    public String getOriginCity() { return originCity; }
    public String getOriginState() { return originState; }
    public String getOriginCountry() { return originCountry; }
    public String getOriginPostalCode() { return originPostalCode; }
    public String getDestinationAddress() { return destinationAddress; }
    public String getDestinationCity() { return destinationCity; }
    public String getDestinationState() { return destinationState; }
    public String getDestinationCountry() { return destinationCountry; }
    public String getDestinationPostalCode() { return destinationPostalCode; }
    public String getNotes() { return notes; }
    public String getLabelUrl() { return labelUrl; }
    public String getReturnLabelUrl() { return returnLabelUrl; }
    public boolean isSignatureRequired() { return signatureRequired; }
    public boolean isInsuranceRequired() { return insuranceRequired; }
    public BigDecimal getDeclaredValue() { return declaredValue; }
    public String getCustomsInfo() { return customsInfo; }
    public String getCustomsValue() { return customsValue; }
    public String getCustomsCurrency() { return customsCurrency; }

    public static Fulfillment create(OrderId orderId,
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
    ) {
        return new Fulfillment(FulfillmentId.generate(), orderId, userId, trackingNumber, 
        carrier, serviceType, weight, weightUnit, fulfillmentCost, status, 
        estimatedDeliveryDate, actualDeliveryDate, 
        originAddress, originCity, originState, originCountry, originPostalCode, 
        destinationAddress, destinationCity, destinationState, destinationCountry, 
        destinationPostalCode, notes, labelUrl, returnLabelUrl, 
        signatureRequired, insuranceRequired, declaredValue, 
        customsInfo, customsValue, customsCurrency);
    }

    public static Fulfillment restore(
        FulfillmentId id,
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
    ) {
        return new Fulfillment(id, orderId, userId, trackingNumber, carrier, serviceType, weight,
            weightUnit, fulfillmentCost, status, estimatedDeliveryDate, actualDeliveryDate,
            originAddress, originCity, originState, originCountry, originPostalCode,
            destinationAddress, destinationCity, destinationState, destinationCountry,
            destinationPostalCode, notes, labelUrl, returnLabelUrl, signatureRequired,
            insuranceRequired, declaredValue, customsInfo, customsValue, customsCurrency);
    }

    public void updateDetails(FulfillmentDetails newFulfillment) {
            this.orderId = newFulfillment.orderId();
            this.userId = newFulfillment.userId();
            this.trackingNumber = newFulfillment.trackingNumber();
            this.carrier = newFulfillment.carrier();
            this.serviceType = newFulfillment.serviceType();
            this.weight = newFulfillment.weight();
            this.weightUnit = newFulfillment.weightUnit();
            this.fulfillmentCost = newFulfillment.fulfillmentCost();
            this.status = newFulfillment.status();
            this.estimatedDeliveryDate = newFulfillment.estimatedDeliveryDate();
            this.actualDeliveryDate = newFulfillment.actualDeliveryDate();
            this.originAddress = newFulfillment.originAddress();
            this.originCity = newFulfillment.originCity();
            this.originState = newFulfillment.originState();
            this.originCountry = newFulfillment.originCountry();
            this.originPostalCode = newFulfillment.originPostalCode();
            this.destinationAddress = newFulfillment.destinationAddress();
            this.destinationCity = newFulfillment.destinationCity();
            this.destinationState = newFulfillment.destinationState();
            this.destinationCountry = newFulfillment.destinationCountry();
            this.destinationPostalCode = newFulfillment.destinationPostalCode();
            this.notes = newFulfillment.notes();
            this.labelUrl = newFulfillment.labelUrl();
            this.returnLabelUrl = newFulfillment.returnLabelUrl();
            this.signatureRequired = newFulfillment.signatureRequired();
            this.insuranceRequired = newFulfillment.insuranceRequired();
            this.declaredValue = newFulfillment.declaredValue();
            this.customsInfo = newFulfillment.customsInfo();
            this.customsValue = newFulfillment.customsValue();
            this.customsCurrency = newFulfillment.customsCurrency();
        }
    private Fulfillment(){}

    private Fulfillment(
        FulfillmentId id,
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
        String customsCurrency) {
        this.id = id;
        this.orderId = orderId;
        this.userId = userId;
        this.trackingNumber = trackingNumber;
        this.carrier = carrier;
        this.serviceType = serviceType;
        this.weight = weight;
        this.weightUnit = weightUnit;
        this.fulfillmentCost = fulfillmentCost;
        this.status = status;
        this.estimatedDeliveryDate = estimatedDeliveryDate;
        this.actualDeliveryDate = actualDeliveryDate;
        this.originAddress = originAddress;
        this.originCity = originCity;
        this.originState = originState;
        this.originCountry = originCountry;
        this.originPostalCode = originPostalCode;
        this.destinationAddress = destinationAddress;
        this.destinationCity = destinationCity;
        this.destinationState = destinationState;
        this.destinationCountry = destinationCountry;
        this.destinationPostalCode = destinationPostalCode;
        this.notes = notes;
        this.labelUrl = labelUrl;
        this.returnLabelUrl = returnLabelUrl;
        this.signatureRequired = signatureRequired;
        this.insuranceRequired = insuranceRequired;
        this.declaredValue = declaredValue;
        this.customsInfo = customsInfo;
        this.customsValue = customsValue;
        this.customsCurrency = customsCurrency;
    }

    public void calculateFulfillmentCost(){
        BigDecimal baseCost = BigDecimal.valueOf(5.00);
        BigDecimal perKgRate = BigDecimal.valueOf(1.50);
        BigDecimal weight = getWeight() != null ? getWeight() : BigDecimal.ONE;

        BigDecimal cost = baseCost.add(perKgRate.multiply(weight));

        if ("express".equalsIgnoreCase(getServiceType())){
            cost = cost.multiply(BigDecimal.valueOf(1.5));
        } else if ("overnight".equalsIgnoreCase(getServiceType())){
            cost = cost.multiply(BigDecimal.valueOf(2.0));
        }

        if(isInsuranceRequired()){
            BigDecimal declaredValue = getDeclaredValue() != null ? getDeclaredValue() : BigDecimal.ZERO;
            cost = cost.add(declaredValue.multiply(BigDecimal.valueOf(0.02)));
        }

        this.fulfillmentCost = cost.setScale(2, java.math.RoundingMode.HALF_UP);
    }

    public void markCreated() { status = "created"; }

    public void generateLabel() {
        labelUrl = "https://fulfillment-carrier.com/labels/" + trackingNumber;
        status = "label_generated";
    }

    public void updateStatus(String status, LocalDateTime now) {
        this.status = status;
        if ("delivered".equals(status)) actualDeliveryDate = now;
    }

    public void updateTracking(TrackingNumber trackingNumber, String status, LocalDateTime now) {
        this.trackingNumber = trackingNumber;
        updateStatus(status, now);
    }

    public FulfillmentId getFulfillmentId() {
        return id;
    }

    public OrderId getOrderIdentifier() {
        return orderId;
    }

    public UserId getUserIdentifier() {
        return userId;
    }

    public TrackingNumber getTrackingNumberVo() {
        return trackingNumber;
    }
}
