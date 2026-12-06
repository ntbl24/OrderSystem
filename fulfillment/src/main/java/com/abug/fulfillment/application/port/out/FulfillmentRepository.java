package com.abug.fulfillment.application.port.out;

import java.util.Optional;

import com.abug.fulfillment.domain.OrderId;
import com.abug.fulfillment.domain.Fulfillment;
import com.abug.fulfillment.domain.FulfillmentId;
import com.abug.fulfillment.domain.TrackingNumber;

public interface FulfillmentRepository {
    Optional<Fulfillment> findById(FulfillmentId fulfillmentId);

    Fulfillment save(Fulfillment fulfillment);

    boolean existsById(FulfillmentId id);

    void deleteById(FulfillmentId id);

    Optional<Fulfillment> findByOrderId(OrderId orderId);

    Optional<Fulfillment> findByTrackingNumber(TrackingNumber trackingNumber);
}
