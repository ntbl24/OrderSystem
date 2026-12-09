package com.abug.fulfillment.infrastructure.configuration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration(proxyBeanMethods = false)
public class RestClientConfig {

    @Bean("inventoryRestClient")
    RestClient inventoryRestClient(FulfillmentProperties properties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(8000);
        RestClient.Builder builder = RestClient.builder()
                .baseUrl(properties.getServices().getInventory().getUrl())
                .requestFactory(factory);
        String token = properties.getServices().getInventory().getServiceToken();
        if (token != null && !token.isBlank()) {
            builder.defaultHeader("Authorization", "Bearer " + token);
        }
        return builder.build();
    }

    @Bean("orderRestClient")
    RestClient orderRestClient(FulfillmentProperties properties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(5000);
        RestClient.Builder builder = RestClient.builder()
                .baseUrl(properties.getServices().getOrder().getUrl())
                .requestFactory(factory);
        String token = properties.getServices().getOrder().getServiceToken();
        if (token != null && !token.isBlank()) {
            builder.defaultHeader("Authorization", "Bearer " + token);
        }
        return builder.build();
    }
}

