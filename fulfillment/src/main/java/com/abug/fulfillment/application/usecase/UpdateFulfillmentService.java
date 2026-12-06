package com.abug.fulfillment.application.usecase;

import com.abug.fulfillment.application.port.in.FulfillmentCommand;
import com.abug.fulfillment.application.port.in.UpdateFulfillmentUseCase;
import com.abug.fulfillment.application.port.out.FulfillmentRepository;
import com.abug.fulfillment.common.exception.AppException;
import com.abug.fulfillment.common.exception.ErrorCode;
import com.abug.fulfillment.domain.Fulfillment;
import com.abug.fulfillment.domain.FulfillmentDetails;
import com.abug.fulfillment.domain.FulfillmentId;
import com.abug.fulfillment.domain.TrackingNumber;
import lombok.RequiredArgsConstructor;

import java.time.LocalDateTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UpdateFulfillmentService implements UpdateFulfillmentUseCase {
    
    private final FulfillmentRepository fulfillmentRepository;

    @Transactional
    public Fulfillment updateFulfillment(FulfillmentId id, FulfillmentCommand command) {
        Fulfillment existingFulfillment = fulfillmentRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.FULFILLMENT_NOT_FOUND));

        FulfillmentDetails details = FulfillmentCommandMapper.toDetails(command);

        existingFulfillment.updateDetails(details);

        return fulfillmentRepository.save(existingFulfillment);
    }

    @Transactional 
    public Fulfillment updateFulfillmentStatus(FulfillmentId id, String status) {
        Fulfillment fulfillment = fulfillmentRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.FULFILLMENT_NOT_FOUND));
        
        fulfillment.updateStatus(status, LocalDateTime.now());
        fulfillment = fulfillmentRepository.save(fulfillment);
        
        return fulfillment;
    }

    @Transactional
    public Fulfillment updateTrackingInfo(FulfillmentId id, String trackingNumber, String status) {
        Fulfillment fulfillment = fulfillmentRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.FULFILLMENT_NOT_FOUND));
        fulfillment.updateTracking(TrackingNumber.of(trackingNumber), status, LocalDateTime.now());
        fulfillment = fulfillmentRepository.save(fulfillment);
        
        return fulfillment;
    }
}
