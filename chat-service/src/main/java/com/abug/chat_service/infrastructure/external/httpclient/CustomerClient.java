package com.abug.chat_service.infrastructure.external.httpclient;

import com.abug.chat_service.common.response.ApiResponse;
import com.abug.chat_service.infrastructure.external.httpclient.dto.CustomerUserResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "customer-service", url = "${app.services.customer.url}")
public interface CustomerClient {
    @GetMapping("/internal/customers/user/{userId}")
    ApiResponse<CustomerUserResponse> getCustomer(@PathVariable String userId);
}
