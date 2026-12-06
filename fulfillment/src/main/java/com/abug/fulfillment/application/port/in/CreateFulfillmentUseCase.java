package com.abug.fulfillment.application.port.in;

import com.abug.fulfillment.domain.Fulfillment;

public interface CreateFulfillmentUseCase {
    Fulfillment createFulfillment(FulfillmentCommand command);
}
