package com.abug.fulfillment.application.usecase;

import com.abug.fulfillment.application.port.in.FulfillmentCommand;
import com.abug.fulfillment.domain.Fulfillment;
import com.abug.fulfillment.domain.FulfillmentDetails;

final class FulfillmentCommandMapper {
    private FulfillmentCommandMapper() {}

    static Fulfillment toDomain(FulfillmentCommand command) {
        Fulfillment result = Fulfillment.create(
            command.orderId(),
            command.userId(),
            command.trackingNumber(),
            command.carrier(),
            command.serviceType(),
            command.weight(),
            command.weightUnit(),
            command.fulfillmentCost(),
            command.status(),
            command.estimatedDeliveryDate(),
            command.actualDeliveryDate(),
            command.originAddress(),
            command.originCity(),
            command.originState(),
            command.originCountry(),
            command.originPostalCode(),
            command.destinationAddress(),
            command.destinationCity(),
            command.destinationState(),
            command.destinationCountry(),
            command.destinationPostalCode(),
            command.notes(),
            command.labelUrl(),
            command.returnLabelUrl(),
            command.signatureRequired(),
            command.insuranceRequired(),
            command.declaredValue(),
            command.customsInfo(),
            command.customsValue(),
            command.customsCurrency()
        );
        return result;
    }

     static FulfillmentDetails toDetails(FulfillmentCommand command) {
        return new FulfillmentDetails(
            command.orderId(),
            command.userId(),
            command.trackingNumber(),
            command.carrier(),
            command.serviceType(),
            command.weight(),
            command.weightUnit(),
            command.fulfillmentCost(),
            command.status(),
            command.estimatedDeliveryDate(),
            command.actualDeliveryDate(),
            command.originAddress(),
            command.originCity(),
            command.originState(),
            command.originCountry(),
            command.originPostalCode(),
            command.destinationAddress(),
            command.destinationCity(),
            command.destinationState(),
            command.destinationCountry(),
            command.destinationPostalCode(),
            command.notes(),
            command.labelUrl(),
            command.returnLabelUrl(),
            command.signatureRequired(),
            command.insuranceRequired(),
            command.declaredValue(),
            command.customsInfo(),
            command.customsValue(),
            command.customsCurrency()
        );
    }
}
