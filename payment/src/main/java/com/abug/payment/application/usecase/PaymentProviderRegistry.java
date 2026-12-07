package com.abug.payment.application.usecase;

import com.abug.payment.application.port.out.PaymentProvider;
import com.abug.payment.common.exception.AppException;
import com.abug.payment.common.exception.ErrorCode;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class PaymentProviderRegistry {
    private final Map<String, PaymentProvider> providers;

    public PaymentProviderRegistry(List<PaymentProvider> providerList) {
        this.providers = providerList.stream()
                .collect(Collectors.toUnmodifiableMap(
                        p -> p.providerCode().trim().toLowerCase(Locale.ROOT),
                        Function.identity()
                ));
    }

    public PaymentProvider resolve(String providerCode) {
        if (providerCode == null || providerCode.isBlank()) {
            throw new AppException(ErrorCode.UNSUPPORTED_PROVIDER);
        }
        PaymentProvider provider = providers.get(providerCode.trim().toLowerCase(Locale.ROOT));
        if (provider == null) {
            throw new AppException(ErrorCode.UNSUPPORTED_PROVIDER, "Unsupported provider: " + providerCode);
        }
        return provider;
    }
}

