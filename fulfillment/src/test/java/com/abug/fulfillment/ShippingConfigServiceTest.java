package com.abug.fulfillment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.abug.fulfillment.application.usecase.ShippingConfigService;
import com.abug.fulfillment.common.exception.AppException;
import com.abug.fulfillment.common.exception.ErrorCode;
import com.abug.fulfillment.infrastructure.configuration.FulfillmentProperties;
import com.abug.fulfillment.infrastructure.persistence.entity.ShippingOptionEntity;
import com.abug.fulfillment.infrastructure.persistence.entity.ShippingRateEntity;
import com.abug.fulfillment.infrastructure.persistence.repository.AuditLogJpaRepository;
import com.abug.fulfillment.infrastructure.persistence.repository.FulfillmentProviderJpaRepository;
import com.abug.fulfillment.infrastructure.persistence.repository.ShippingOptionJpaRepository;
import com.abug.fulfillment.infrastructure.persistence.repository.ShippingRateJpaRepository;
import com.abug.fulfillment.infrastructure.security.SecurityContextCurrentActor;
import com.abug.fulfillment.infrastructure.web.dto.ShippingDtos.DestinationAddressInput;
import com.abug.fulfillment.infrastructure.web.dto.ShippingDtos.ResolveShippingOptionsRequest;
import com.abug.fulfillment.infrastructure.web.dto.ShippingDtos.ResolvedShippingOptionResponse;
import com.abug.fulfillment.infrastructure.web.dto.ShippingDtos.ValidateShippingOptionRequest;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ShippingConfigServiceTest {

    @Mock private ShippingOptionJpaRepository optionRepository;
    @Mock private ShippingRateJpaRepository rateRepository;
    @Mock private FulfillmentProviderJpaRepository providerRepository;
    @Mock private AuditLogJpaRepository auditLogRepository;
    @Mock private SecurityContextCurrentActor currentActor;

    private FulfillmentProperties properties;
    private ShippingConfigService service;

    private static final UUID DEFAULT_LOC = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @BeforeEach
    void setUp() {
        properties = new FulfillmentProperties();
        properties.setDefaultLocationId(DEFAULT_LOC);
        service = new ShippingConfigService(
                optionRepository, rateRepository, providerRepository, auditLogRepository, currentActor, properties);
    }

    @Test
    void resolveOptions_whenMultipleRatesMatch_shouldSelectMostSpecificRate() {
        // Given
        ShippingOptionEntity option = ShippingOptionEntity.create(
                "STANDARD", "Standard Delivery", null, "manual", "SHIPPING", "FLAT", true, 2, 4, null);
        ShippingRateEntity fallbackRate = ShippingRateEntity.create(
                option.getId(), "VN", null, null, 35000L, "VND", null, null, true);
        ShippingRateEntity provinceSpecific = ShippingRateEntity.create(
                option.getId(), "VN", "HCM", DEFAULT_LOC, 20000L, "VND", null, null, true);

        when(optionRepository.findByEnabledTrue()).thenReturn(List.of(option));
        when(rateRepository.findByShippingOptionIdAndEnabledTrueAndCountryCode(option.getId(), "VN"))
                .thenReturn(List.of(fallbackRate, provinceSpecific));

        var request = new ResolveShippingOptionsRequest(
                new DestinationAddressInput("VN", "HCM", "District 1", "Ben Nghe"),
                150000L, "VND", List.of());

        // When
        List<ResolvedShippingOptionResponse> result = service.resolveOptions(request);

        // Then
        assertThat(result).hasSize(1);
        assertThat(result.getFirst().amount()).isEqualTo(20000L);
        assertThat(result.getFirst().originLocationId()).isEqualTo(DEFAULT_LOC);
    }

    @Test
    void validateOption_whenFeeChanged_shouldThrowShippingOptionUnavailable() {
        // Given
        ShippingOptionEntity option = ShippingOptionEntity.create(
                "STANDARD", "Standard Delivery", null, "manual", "SHIPPING", "FLAT", true, 2, 4, null);
        ShippingRateEntity rate = ShippingRateEntity.create(
                option.getId(), "VN", "HCM", DEFAULT_LOC, 25000L, "VND", null, null, true);

        when(optionRepository.findById(option.getId())).thenReturn(Optional.of(option));
        when(rateRepository.findByShippingOptionIdAndEnabledTrueAndCountryCode(option.getId(), "VN"))
                .thenReturn(List.of(rate));

        var request = new ValidateShippingOptionRequest(
                new DestinationAddressInput("VN", "HCM", "District 1", "Ben Nghe"),
                100000L, "VND", 20000L);

        // When / Then
        assertThatThrownBy(() -> service.validateOption(option.getId(), request))
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo(ErrorCode.SHIPPING_OPTION_UNAVAILABLE);
    }

    @Test
    void validateOption_whenNoRateForAddress_shouldThrowAddressNotServiceable() {
        // Given
        ShippingOptionEntity option = ShippingOptionEntity.create(
                "STANDARD", "Standard Delivery", null, "manual", "SHIPPING", "FLAT", true, 2, 4, null);

        when(optionRepository.findById(option.getId())).thenReturn(Optional.of(option));
        when(rateRepository.findByShippingOptionIdAndEnabledTrueAndCountryCode(option.getId(), "JP"))
                .thenReturn(List.of());

        var request = new ValidateShippingOptionRequest(
                new DestinationAddressInput("JP", "Tokyo", null, null),
                100000L, "VND", null);

        // When / Then
        assertThatThrownBy(() -> service.validateOption(option.getId(), request))
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo(ErrorCode.ADDRESS_NOT_SERVICEABLE);
    }
}

