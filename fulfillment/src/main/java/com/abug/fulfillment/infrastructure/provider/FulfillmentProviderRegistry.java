package com.abug.fulfillment.infrastructure.provider;

import com.abug.fulfillment.application.port.out.provider.FulfillmentProvider;
import com.abug.fulfillment.common.exception.AppException;
import com.abug.fulfillment.common.exception.ErrorCode;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class FulfillmentProviderRegistry {

    private final Map<String, FulfillmentProvider> providers;

    public FulfillmentProviderRegistry(List<FulfillmentProvider> providerList) {
        this.providers = providerList.stream()
                .collect(Collectors.toUnmodifiableMap(FulfillmentProvider::providerId, Function.identity()));
    }

    public FulfillmentProvider getRequired(String providerId) {
        FulfillmentProvider provider = providers.get(providerId);
        if (provider == null) {
            throw new AppException(ErrorCode.PROVIDER_NOT_FOUND, "Unknown fulfillment provider: " + providerId);
        }
        return provider;
    }
}

