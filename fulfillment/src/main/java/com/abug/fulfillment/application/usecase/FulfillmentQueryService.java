package com.abug.fulfillment.application.usecase;

import java.util.Optional;

import com.abug.fulfillment.common.exception.AppException;
import com.abug.fulfillment.common.exception.ErrorCode;
import com.abug.fulfillment.domain.OrderId;
import org.springframework.stereotype.Service;

import com.abug.fulfillment.application.port.in.FulfillmentQueryUseCase;
import com.abug.fulfillment.application.port.out.FulfillmentRepository;
import com.abug.fulfillment.domain.Fulfillment;
import com.abug.fulfillment.domain.FulfillmentId;
import com.abug.fulfillment.domain.TrackingNumber;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class FulfillmentQueryService implements FulfillmentQueryUseCase {
    private final FulfillmentRepository fulfillmentRepository;

    public Fulfillment getFulfillmentById(FulfillmentId id){
        return fulfillmentRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.FULFILLMENT_NOT_FOUND));
    }

    public Fulfillment getFulfillmentByOrderId(OrderId orderId) {
        return fulfillmentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new AppException(ErrorCode.FULFILLMENT_NOT_FOUND));
    }

    public Fulfillment getFulfillmentByTrackingNumber(TrackingNumber trackingNumber) {
        return fulfillmentRepository.findByTrackingNumber(trackingNumber)
                .orElseThrow(() -> new AppException(ErrorCode.FULFILLMENT_NOT_FOUND));
    }

}
