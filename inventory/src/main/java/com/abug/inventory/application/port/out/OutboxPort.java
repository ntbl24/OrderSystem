package com.abug.inventory.application.port.out;

import java.util.UUID;

public interface OutboxPort {
    void publish(String eventType, UUID aggregateId, Object payload);
}

