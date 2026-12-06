package com.abug.catalog.application.port.out;

import java.util.UUID;

public interface CatalogEventPort {
    void record(String eventType, UUID aggregateId);
}
