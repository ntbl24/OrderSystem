package com.abug.cart.infrastructure.configuration;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

public class AuthenticationRequestInterceptor implements RequestInterceptor {
    @org.springframework.beans.factory.annotation.Value("${app.services.catalog.service-token:}")
    private String serviceToken;

    @Override
    public void apply(RequestTemplate requestTemplate) {
        var attributes = RequestContextHolder.getRequestAttributes();
        boolean internal = !(attributes instanceof ServletRequestAttributes)
                || ((ServletRequestAttributes) attributes).getRequest().getRequestURI().contains("/internal/");
        if (internal) {
            if (!StringUtils.hasText(serviceToken)) throw new IllegalStateException("Catalog service credentials are required");
            requestTemplate.removeHeader("Authorization");
            requestTemplate.header("Authorization", "Bearer " + serviceToken);
            return;
        }
        if (attributes instanceof ServletRequestAttributes attrs) {
            String authHeader = attrs.getRequest().getHeader("Authorization");
            if (StringUtils.hasText(authHeader)) {
                requestTemplate.header("Authorization", authHeader);
            }
        }
    }
}
