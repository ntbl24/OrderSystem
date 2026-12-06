package com.abug.inventory.application.usecase;

import com.abug.inventory.application.port.in.StockLocationUseCase;
import com.abug.inventory.application.port.out.ClockPort;
import com.abug.inventory.application.port.out.InventoryLevelRepository;
import com.abug.inventory.application.port.out.StockLocationRepository;
import com.abug.inventory.domain.exception.BusinessRuleViolationException;
import com.abug.inventory.domain.exception.ConflictException;
import com.abug.inventory.domain.exception.ResourceNotFoundException;
import com.abug.inventory.domain.model.StockLocation;
import com.abug.inventory.domain.valueobject.StockLocationId;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StockLocationService implements StockLocationUseCase {
    private final StockLocationRepository locationRepository;
    private final InventoryLevelRepository levelRepository;
    private final ClockPort clock;

    @Override
    @Transactional
    public StockLocation createLocation(CreateLocationCommand command) {
        if (locationRepository.existsByNameIgnoreCase(command.name().trim())) {
            throw new ConflictException("Stock location with name '" + command.name() + "' already exists");
        }
        Instant now = clock.now();
        boolean shouldBeDefault = command.isDefault() || locationRepository.findDefault().isEmpty();
        if (shouldBeDefault) {
            locationRepository.findDefault().ifPresent(existing -> {
                existing.unmarkDefault(now);
                locationRepository.save(existing);
            });
        }
        StockLocation location = StockLocation.create(command.name(), command.address(), shouldBeDefault, now);
        return locationRepository.save(location);
    }

    @Override
    @Transactional
    public StockLocation updateLocation(UpdateLocationCommand command) {
        StockLocation location = getLocation(command.locationId());
        if (!location.name().equalsIgnoreCase(command.name().trim())
                && locationRepository.existsByNameIgnoreCase(command.name().trim())) {
            throw new ConflictException("Stock location with name '" + command.name() + "' already exists");
        }
        location.updateDetails(command.name(), command.address(), clock.now());
        return locationRepository.save(location);
    }

    @Override
    @Transactional
    public StockLocation setDefaultLocation(StockLocationId locationId) {
        Instant now = clock.now();
        StockLocation target = getLocation(locationId);
        target.markAsDefault(now);
        locationRepository.findDefault()
                .filter(existing -> !existing.id().equals(locationId))
                .ifPresent(existing -> {
                    existing.unmarkDefault(now);
                    locationRepository.save(existing);
                });
        return locationRepository.save(target);
    }

    @Override
    @Transactional
    public StockLocation activateLocation(StockLocationId locationId) {
        StockLocation location = getLocation(locationId);
        location.activate(clock.now());
        return locationRepository.save(location);
    }

    @Override
    @Transactional
    public StockLocation deactivateLocation(StockLocationId locationId) {
        StockLocation location = getLocation(locationId);
        location.deactivate(clock.now());
        return locationRepository.save(location);
    }

    @Override
    @Transactional
    public void deleteLocation(StockLocationId locationId) {
        StockLocation location = getLocation(locationId);
        if (location.isDefault()) {
            throw new BusinessRuleViolationException("Default stock location cannot be deleted");
        }
        if (levelRepository.existsByLocationId(locationId)) {
            throw new BusinessRuleViolationException(
                    "Location has inventory data and cannot be deleted; deactivate it instead");
        }
        locationRepository.deleteById(locationId);
    }

    @Override
    public StockLocation getLocation(StockLocationId locationId) {
        return locationRepository.findById(locationId)
                .orElseThrow(() -> new ResourceNotFoundException("Stock location not found: " + locationId));
    }

    @Override
    public List<StockLocation> listLocations(boolean activeOnly) {
        return locationRepository.findAll(activeOnly);
    }
}

