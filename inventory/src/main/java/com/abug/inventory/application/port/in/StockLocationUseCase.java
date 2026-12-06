package com.abug.inventory.application.port.in;

import com.abug.inventory.domain.model.StockLocation;
import com.abug.inventory.domain.valueobject.Address;
import com.abug.inventory.domain.valueobject.StockLocationId;
import java.util.List;

public interface StockLocationUseCase {
    StockLocation createLocation(CreateLocationCommand command);
    StockLocation updateLocation(UpdateLocationCommand command);
    StockLocation setDefaultLocation(StockLocationId locationId);
    StockLocation activateLocation(StockLocationId locationId);
    StockLocation deactivateLocation(StockLocationId locationId);
    void deleteLocation(StockLocationId locationId);
    StockLocation getLocation(StockLocationId locationId);
    List<StockLocation> listLocations(boolean activeOnly);

    record CreateLocationCommand(String name, Address address, boolean isDefault) {}
    record UpdateLocationCommand(StockLocationId locationId, String name, Address address) {}
}

