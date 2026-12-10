package com.abug.fulfillment.application.usecase;

import com.abug.fulfillment.common.exception.AppException;
import com.abug.fulfillment.common.exception.ErrorCode;
import com.abug.fulfillment.infrastructure.configuration.FulfillmentProperties;
import com.abug.fulfillment.infrastructure.persistence.entity.AuditLogEntity;
import com.abug.fulfillment.infrastructure.persistence.entity.FulfillmentProviderEntity;
import com.abug.fulfillment.infrastructure.persistence.entity.ShippingOptionEntity;
import com.abug.fulfillment.infrastructure.persistence.entity.ShippingRateEntity;
import com.abug.fulfillment.infrastructure.persistence.repository.AuditLogJpaRepository;
import com.abug.fulfillment.infrastructure.persistence.repository.FulfillmentProviderJpaRepository;
import com.abug.fulfillment.infrastructure.persistence.repository.ShippingOptionJpaRepository;
import com.abug.fulfillment.infrastructure.persistence.repository.ShippingRateJpaRepository;
import com.abug.fulfillment.infrastructure.security.SecurityContextCurrentActor;
import com.abug.fulfillment.infrastructure.web.dto.ShippingDtos.CreateShippingOptionRequest;
import com.abug.fulfillment.infrastructure.web.dto.ShippingDtos.CreateShippingRateRequest;
import com.abug.fulfillment.infrastructure.web.dto.ShippingDtos.FulfillmentProviderResponse;
import com.abug.fulfillment.infrastructure.web.dto.ShippingDtos.ResolveShippingOptionsRequest;
import com.abug.fulfillment.infrastructure.web.dto.ShippingDtos.ResolvedShippingOptionResponse;
import com.abug.fulfillment.infrastructure.web.dto.ShippingDtos.ShippingOptionResponse;
import com.abug.fulfillment.infrastructure.web.dto.ShippingDtos.ShippingRateResponse;
import com.abug.fulfillment.infrastructure.web.dto.ShippingDtos.UpdateShippingOptionRequest;
import com.abug.fulfillment.infrastructure.web.dto.ShippingDtos.UpdateShippingRateRequest;
import com.abug.fulfillment.infrastructure.web.dto.ShippingDtos.ValidateShippingOptionRequest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ShippingConfigService {

    private final ShippingOptionJpaRepository optionRepository;
    private final ShippingRateJpaRepository rateRepository;
    private final FulfillmentProviderJpaRepository providerRepository;
    private final AuditLogJpaRepository auditLogRepository;
    private final SecurityContextCurrentActor currentActor;
    private final FulfillmentProperties properties;

    @Transactional
    public ShippingOptionResponse createOption(CreateShippingOptionRequest request) {
        String normalizedCode = request.code().trim().toUpperCase(Locale.ROOT);
        if (optionRepository.existsByCode(normalizedCode)) {
            throw new AppException(ErrorCode.SHIPPING_OPTION_EXISTED);
        }
        ensureProviderExistsAndEnabled(request.providerId());
        ShippingOptionEntity saved = optionRepository.save(ShippingOptionEntity.create(
                normalizedCode,
                request.name().trim(),
                request.description(),
                request.providerId().trim(),
                request.deliveryType(),
                request.priceType(),
                request.enabled() == null || request.enabled(),
                request.estimatedDaysMin(),
                request.estimatedDaysMax(),
                request.metadata()
        ));
        audit("CREATE_SHIPPING_OPTION", "SHIPPING_OPTION", saved.getId().toString(), null, saved.getCode());
        return toOptionResponse(saved);
    }

    @Transactional
    public ShippingOptionResponse updateOption(UUID id, UpdateShippingOptionRequest request) {
        ShippingOptionEntity option = optionRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.SHIPPING_OPTION_NOT_FOUND));
        ensureProviderExistsAndEnabled(request.providerId());
        option.setName(request.name().trim());
        option.setDescription(request.description());
        option.setProviderId(request.providerId().trim());
        if (request.enabled() != null) {
            option.setEnabled(request.enabled());
        }
        option.setEstimatedDaysMin(request.estimatedDaysMin());
        option.setEstimatedDaysMax(request.estimatedDaysMax());
        option.setMetadata(request.metadata());
        ShippingOptionEntity saved = optionRepository.save(option);
        audit("UPDATE_SHIPPING_OPTION", "SHIPPING_OPTION", saved.getId().toString(), null, saved.getCode());
        return toOptionResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<ShippingOptionResponse> listOptions() {
        return optionRepository.findAll().stream().map(this::toOptionResponse).toList();
    }

    @Transactional(readOnly = true)
    public ShippingOptionResponse getOption(UUID id) {
        return optionRepository.findById(id)
                .map(this::toOptionResponse)
                .orElseThrow(() -> new AppException(ErrorCode.SHIPPING_OPTION_NOT_FOUND));
    }

    @Transactional
    public ShippingRateResponse createRate(UUID optionId, CreateShippingRateRequest request) {
        if (!optionRepository.existsById(optionId)) {
            throw new AppException(ErrorCode.SHIPPING_OPTION_NOT_FOUND);
        }
        validateAmountRange(request.minOrderAmount(), request.maxOrderAmount());
        ShippingRateEntity saved = rateRepository.save(ShippingRateEntity.create(
                optionId,
                request.countryCode().trim().toUpperCase(Locale.ROOT),
                normalizeBlank(request.provinceCode()),
                request.originLocationId(),
                request.amount(),
                request.currencyCode(),
                request.minOrderAmount(),
                request.maxOrderAmount(),
                request.enabled() == null || request.enabled()
        ));
        audit("CREATE_SHIPPING_RATE", "SHIPPING_RATE", saved.getId().toString(), request.originLocationId(),
                "option=" + optionId + ",amount=" + saved.getAmount());
        return toRateResponse(saved);
    }

    @Transactional
    public ShippingRateResponse updateRate(UUID optionId, UUID rateId, UpdateShippingRateRequest request) {
        ShippingRateEntity rate = rateRepository.findById(rateId)
                .filter(r -> r.getShippingOptionId().equals(optionId))
                .orElseThrow(() -> new AppException(ErrorCode.SHIPPING_RATE_NOT_FOUND));
        validateAmountRange(request.minOrderAmount(), request.maxOrderAmount());
        rate.setCountryCode(request.countryCode().trim().toUpperCase(Locale.ROOT));
        rate.setProvinceCode(normalizeBlank(request.provinceCode()));
        rate.setOriginLocationId(request.originLocationId());
        rate.setAmount(request.amount());
        rate.setCurrencyCode(request.currencyCode());
        rate.setMinOrderAmount(request.minOrderAmount());
        rate.setMaxOrderAmount(request.maxOrderAmount());
        if (request.enabled() != null) {
            rate.setEnabled(request.enabled());
        }
        ShippingRateEntity saved = rateRepository.save(rate);
        audit("UPDATE_SHIPPING_RATE", "SHIPPING_RATE", saved.getId().toString(), request.originLocationId(),
                "option=" + optionId + ",amount=" + saved.getAmount());
        return toRateResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<ShippingRateResponse> listRates(UUID optionId) {
        if (!optionRepository.existsById(optionId)) {
            throw new AppException(ErrorCode.SHIPPING_OPTION_NOT_FOUND);
        }
        return rateRepository.findByShippingOptionId(optionId).stream().map(this::toRateResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<FulfillmentProviderResponse> listProviders() {
        return providerRepository.findAll().stream()
                .map(p -> new FulfillmentProviderResponse(
                        p.getId(), p.getName(), p.isEnabled(), p.getCapabilities(), p.getCreatedAt(), p.getUpdatedAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ResolvedShippingOptionResponse> resolveOptions(ResolveShippingOptionsRequest request) {
        UUID defaultLocationId = properties.getDefaultLocationId();
        List<ShippingOptionEntity> enabledOptions = optionRepository.findByEnabledTrue();
        List<ResolvedShippingOptionResponse> resolved = new ArrayList<>();

        String countryCode = request.destination().countryCode().trim().toUpperCase(Locale.ROOT);
        String provinceCode = normalizeBlank(request.destination().provinceCode());

        for (ShippingOptionEntity option : enabledOptions) {
            Optional<ShippingRateEntity> bestRate = findBestRate(
                    option.getId(), countryCode, provinceCode, defaultLocationId, request.subtotal(), request.currencyCode());
            if (bestRate.isPresent()) {
                ShippingRateEntity rate = bestRate.get();
                resolved.add(new ResolvedShippingOptionResponse(
                        option.getId(),
                        option.getCode(),
                        option.getName(),
                        option.getProviderId(),
                        rate.getAmount(),
                        rate.getCurrencyCode(),
                        option.getEstimatedDaysMin(),
                        option.getEstimatedDaysMax(),
                        defaultLocationId,
                        option.getMetadata()
                ));
            }
        }
        resolved.sort(Comparator.comparingLong(ResolvedShippingOptionResponse::amount)
                .thenComparing(ResolvedShippingOptionResponse::code));
        return resolved;
    }

    @Transactional(readOnly = true)
    public ResolvedShippingOptionResponse validateOption(UUID optionId, ValidateShippingOptionRequest request) {
        ShippingOptionEntity option = optionRepository.findById(optionId)
                .orElseThrow(() -> new AppException(ErrorCode.SHIPPING_OPTION_NOT_FOUND));
        if (!option.isEnabled()) {
            throw new AppException(ErrorCode.SHIPPING_OPTION_UNAVAILABLE, "Shipping option is disabled");
        }

        UUID defaultLocationId = properties.getDefaultLocationId();
        String countryCode = request.destination().countryCode().trim().toUpperCase(Locale.ROOT);
        String provinceCode = normalizeBlank(request.destination().provinceCode());

        ShippingRateEntity rate = findBestRate(
                option.getId(), countryCode, provinceCode, defaultLocationId, request.subtotal(), request.currencyCode())
                .orElseThrow(() -> new AppException(ErrorCode.ADDRESS_NOT_SERVICEABLE));

        if (request.expectedAmount() != null && request.expectedAmount() != rate.getAmount()) {
            throw new AppException(ErrorCode.SHIPPING_OPTION_UNAVAILABLE,
                    "Shipping fee changed from " + request.expectedAmount() + " to " + rate.getAmount());
        }

        return new ResolvedShippingOptionResponse(
                option.getId(),
                option.getCode(),
                option.getName(),
                option.getProviderId(),
                rate.getAmount(),
                rate.getCurrencyCode(),
                option.getEstimatedDaysMin(),
                option.getEstimatedDaysMax(),
                defaultLocationId,
                option.getMetadata()
        );
    }

    private Optional<ShippingRateEntity> findBestRate(
            UUID optionId,
            String countryCode,
            String provinceCode,
            UUID originLocationId,
            long subtotal,
            String currencyCode) {
        List<ShippingRateEntity> candidates = rateRepository
                .findByShippingOptionIdAndEnabledTrueAndCountryCode(optionId, countryCode);

        return candidates.stream()
                .filter(r -> currencyCode.equalsIgnoreCase(r.getCurrencyCode()))
                .filter(r -> r.getMinOrderAmount() == null || subtotal >= r.getMinOrderAmount())
                .filter(r -> r.getMaxOrderAmount() == null || subtotal <= r.getMaxOrderAmount())
                .filter(r -> r.getOriginLocationId() == null || r.getOriginLocationId().equals(originLocationId))
                .filter(r -> r.getProvinceCode() == null || (provinceCode != null && r.getProvinceCode().equalsIgnoreCase(provinceCode)))
                .max(Comparator
                        .comparingInt((ShippingRateEntity r) -> specificityScore(r, originLocationId, provinceCode))
                        .thenComparing(Comparator.comparingLong(ShippingRateEntity::getAmount).reversed()));
    }

    private int specificityScore(ShippingRateEntity rate, UUID originLocationId, String provinceCode) {
        int score = 0;
        if (originLocationId != null && originLocationId.equals(rate.getOriginLocationId())) {
            score += 2;
        }
        if (provinceCode != null && provinceCode.equalsIgnoreCase(rate.getProvinceCode())) {
            score += 1;
        }
        return score;
    }

    private void ensureProviderExistsAndEnabled(String providerId) {
        FulfillmentProviderEntity provider = providerRepository.findById(providerId.trim())
                .orElseThrow(() -> new AppException(ErrorCode.PROVIDER_NOT_FOUND));
        if (!provider.isEnabled()) {
            throw new AppException(ErrorCode.SHIPPING_OPTION_UNAVAILABLE, "Provider is disabled: " + providerId);
        }
    }

    private void validateAmountRange(Long minOrderAmount, Long maxOrderAmount) {
        if (minOrderAmount != null && maxOrderAmount != null && minOrderAmount > maxOrderAmount) {
            throw new AppException(ErrorCode.INVALID_INPUT, "minOrderAmount cannot exceed maxOrderAmount");
        }
    }

    private String normalizeBlank(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private void audit(String action, String targetType, String targetId, UUID locationId, String details) {
        auditLogRepository.save(AuditLogEntity.create(
                currentActor.currentActorId(), action, targetType, targetId, locationId, details));
    }

    private ShippingOptionResponse toOptionResponse(ShippingOptionEntity e) {
        return new ShippingOptionResponse(
                e.getId(), e.getCode(), e.getName(), e.getDescription(), e.getProviderId(),
                e.getDeliveryType(), e.getPriceType(), e.isEnabled(),
                e.getEstimatedDaysMin(), e.getEstimatedDaysMax(), e.getMetadata(),
                e.getCreatedAt(), e.getUpdatedAt());
    }

    private ShippingRateResponse toRateResponse(ShippingRateEntity e) {
        return new ShippingRateResponse(
                e.getId(), e.getShippingOptionId(), e.getCountryCode(), e.getProvinceCode(),
                e.getOriginLocationId(), e.getAmount(), e.getCurrencyCode(),
                e.getMinOrderAmount(), e.getMaxOrderAmount(), e.isEnabled(),
                e.getCreatedAt(), e.getUpdatedAt());
    }
}

