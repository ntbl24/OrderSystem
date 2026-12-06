package com.abug.fulfillment.application.usecase;

import com.abug.fulfillment.application.port.in.FulfillmentCommandUseCase;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.abug.fulfillment.common.exception.AppException;
import com.abug.fulfillment.common.exception.ErrorCode;
import com.abug.fulfillment.domain.Fulfillment;
import com.abug.fulfillment.domain.FulfillmentId;
import com.abug.fulfillment.application.port.in.FulfillmentCommand;
import com.abug.fulfillment.application.port.out.FulfillmentRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor 
public class FulfillmentCommandService implements FulfillmentCommandUseCase {
    private final FulfillmentRepository fulfillmentRepository;


    @Transactional
    public void deleteFulfillment(FulfillmentId id) {
        if (!fulfillmentRepository.existsById(id)) {
            throw new AppException(ErrorCode.FULFILLMENT_NOT_FOUND);
        }
        fulfillmentRepository.deleteById(id);
    }

    
    @Transactional 
    public Fulfillment calculateFulfillmentCost(FulfillmentCommand command) {
        Fulfillment fulfillment = FulfillmentCommandMapper.toDomain(command);
        fulfillment.calculateFulfillmentCost();
        return fulfillment;
    }

    @Transactional
    public Fulfillment generateFulfillmentLabel(FulfillmentId id){
        Fulfillment fulfillment = fulfillmentRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.FULFILLMENT_NOT_FOUND));
        
        fulfillment.generateLabel();
        fulfillment = fulfillmentRepository.save(fulfillment);

        return fulfillment;
    }

    

}
