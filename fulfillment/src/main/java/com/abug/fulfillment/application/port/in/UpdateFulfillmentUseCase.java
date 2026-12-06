package com.abug.fulfillment.application.port.in;

import com.abug.fulfillment.domain.Fulfillment;
import com.abug.fulfillment.domain.FulfillmentId;

public interface UpdateFulfillmentUseCase {
    Fulfillment updateFulfillment(FulfillmentId id, FulfillmentCommand command);
    Fulfillment updateFulfillmentStatus(FulfillmentId id, String status);
    Fulfillment updateTrackingInfo(FulfillmentId id, String trackingNumber, String status);
}
