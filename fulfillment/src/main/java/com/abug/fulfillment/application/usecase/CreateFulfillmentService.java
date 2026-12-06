package com.abug.fulfillment.application.usecase;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.abug.fulfillment.application.port.in.CreateFulfillmentUseCase;
import com.abug.fulfillment.application.port.in.FulfillmentCommand;
import com.abug.fulfillment.application.port.out.FulfillmentRepository;
import com.abug.fulfillment.domain.Fulfillment;
import lombok.RequiredArgsConstructor;

@Service 
@RequiredArgsConstructor 
public class CreateFulfillmentService implements CreateFulfillmentUseCase{
    private final FulfillmentRepository fulfillmentRepository;

    @Transactional
    public Fulfillment createFulfillment(FulfillmentCommand command) {
        Fulfillment fulfillment = FulfillmentCommandMapper.toDomain(command);
        fulfillment.markCreated();
        fulfillment = fulfillmentRepository.save(fulfillment);
        return fulfillment;
    }
}
