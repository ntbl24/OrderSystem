package com.abug.inventory.infrastructure.web.dto;

import com.abug.inventory.domain.model.StockLocation;
import com.abug.inventory.domain.valueobject.Address;
import jakarta.validation.constraints.NotBlank;
import java.time.Instant;
import java.util.UUID;

public final class StockLocationDtos {
    private StockLocationDtos() {}

    public record CreateLocationRequest(
            @NotBlank(message = "Location name is required") String name,
            AddressDto address,
            boolean isDefault
    ) {}

    public record UpdateLocationRequest(
            @NotBlank(message = "Location name is required") String name,
            AddressDto address
    ) {}

    public record AddressDto(
            String street,
            String city,
            String state,
            String country,
            String postalCode
    ) {
        public Address toDomain() {
            return new Address(street, city, state, country, postalCode);
        }

        public static AddressDto from(Address address) {
            if (address == null) {
                return null;
            }
            return new AddressDto(
                    address.street(),
                    address.city(),
                    address.state(),
                    address.country(),
                    address.postalCode()
            );
        }
    }

    public record StockLocationResponse(
            UUID id,
            String name,
            AddressDto address,
            boolean isDefault,
            boolean isActive,
            Instant createdAt,
            Instant updatedAt
    ) {
        public static StockLocationResponse from(StockLocation location) {
            return new StockLocationResponse(
                    location.id().value(),
                    location.name(),
                    AddressDto.from(location.address()),
                    location.isDefault(),
                    location.isActive(),
                    location.createdAt(),
                    location.updatedAt()
            );
        }
    }
}

