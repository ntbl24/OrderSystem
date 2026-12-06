package com.abug.fulfillment.infrastructure.persistence;

import com.abug.fulfillment.domain.OrderId;
import com.abug.fulfillment.domain.*;
import com.abug.fulfillment.domain.UserId;

public final class FulfillmentPersistenceMapper {
    public static Fulfillment domain(FulfillmentEntity e) {
        Fulfillment d = Fulfillment.restore(
            FulfillmentId.of(e.getId()),
            OrderId.of(e.getOrderId()),
            UserId.of(e.getUserId()),
            TrackingNumber.of(e.getTrackingNumber()),
            e.getCarrier(),
            e.getServiceType(),
            e.getWeight(),
            e.getWeightUnit(),
            e.getFulfillmentCost(),
            e.getStatus(),
            e.getEstimatedDeliveryDate(),
            e.getActualDeliveryDate(),
            e.getOriginAddress(),
            e.getOriginCity(),
            e.getOriginState(),
            e.getOriginCountry(),
            e.getOriginPostalCode(),
            e.getDestinationAddress(),
            e.getDestinationCity(),
            e.getDestinationState(),
            e.getDestinationCountry(),
            e.getDestinationPostalCode(),
            e.getNotes(),
            e.getLabelUrl(),
            e.getReturnLabelUrl(),
            e.isSignatureRequired(),
            e.isInsuranceRequired(),
            e.getDeclaredValue(),
            e.getCustomsInfo(),
            e.getCustomsValue(),
            e.getCustomsCurrency()
        );
        return d;
    }

    public static void copy(Fulfillment d, FulfillmentEntity e) {
        e.update(d.getId().value(),
                d.getOrderId().value(),
                d.getUserId().value(),
                d.getTrackingNumber().value(),
                d.getCarrier(),
                d.getServiceType(),
                d.getWeight(),
                d.getWeightUnit(),
                d.getFulfillmentCost(),
                d.getStatus(),
                d.getEstimatedDeliveryDate(),
                d.getActualDeliveryDate(),
                d.getOriginAddress(),
                d.getOriginCity(),
                d.getOriginState(),
                d.getOriginCountry(),
                d.getOriginPostalCode(),
                d.getDestinationAddress(),
                d.getDestinationCity(),
                d.getDestinationState(),
                d.getDestinationCountry(),
                d.getDestinationPostalCode(),
                d.getNotes(),
                d.getLabelUrl(),
                d.getReturnLabelUrl(),
                d.isSignatureRequired(),
                d.isInsuranceRequired(),
                d.getDeclaredValue(),
                d.getCustomsInfo(),
                d.getCustomsValue(),
                d.getCustomsCurrency());
    }
}
