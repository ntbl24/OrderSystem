package com.abug.inventory.application.port.out;

import com.abug.inventory.domain.model.StockLocation;
import com.abug.inventory.domain.valueobject.StockLocationId;
import java.util.List;
import java.util.Optional;

public interface StockLocationRepository {
    StockLocation save(StockLocation location);
    Optional<StockLocation> findById(StockLocationId id);
    Optional<StockLocation> findDefault();
    List<StockLocation> findAll(boolean activeOnly);
    boolean existsByNameIgnoreCase(String name);
    void deleteById(StockLocationId id);
}

