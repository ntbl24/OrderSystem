package com.abug.fulfillment.application.port.in;

import java.util.Optional;

import com.abug.fulfillment.domain.OrderId;
import com.abug.fulfillment.domain.Fulfillment;
import com.abug.fulfillment.domain.FulfillmentId;
import com.abug.fulfillment.domain.TrackingNumber;

public interface FulfillmentQueryUseCase {
    Fulfillment getFulfillmentById(FulfillmentId id);
    Fulfillment getFulfillmentByOrderId(OrderId orderId);
    Fulfillment getFulfillmentByTrackingNumber(TrackingNumber trackingNumber);
}
