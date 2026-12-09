package com.abug.fulfillment.infrastructure.web.controller;

import com.abug.fulfillment.application.usecase.StoreFulfillmentQueryService;
import com.abug.fulfillment.common.response.ApiResponse;
import com.abug.fulfillment.infrastructure.web.dto.FulfillmentDtos.StoreFulfillmentViewResponse;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/store/orders")
@RequiredArgsConstructor
public class StoreFulfillmentController {

    private final StoreFulfillmentQueryService storeFulfillmentQueryService;

    @GetMapping("/{orderId}/fulfillments")
    public ApiResponse<List<StoreFulfillmentViewResponse>> getOrderFulfillments(@PathVariable UUID orderId) {
        return ApiResponse.success(storeFulfillmentQueryService.getOrderFulfillments(orderId));
    }
}

