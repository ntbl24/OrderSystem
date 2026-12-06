package com.abug.fulfillment.application.port.in;

import com.abug.fulfillment.domain.Fulfillment;
import com.abug.fulfillment.domain.FulfillmentId;

public interface FulfillmentCommandUseCase {
    void deleteFulfillment(FulfillmentId id);
    Fulfillment calculateFulfillmentCost(FulfillmentCommand command);
    Fulfillment generateFulfillmentLabel(FulfillmentId id);
    
}
