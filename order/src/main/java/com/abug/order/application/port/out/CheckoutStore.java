package com.abug.order.application.port.out;

import com.abug.order.domain.model.CheckoutSaga;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

public interface CheckoutStore {
    CheckoutSaga create(CheckoutSaga saga);
    Optional<CheckoutSaga> find(UUID id);
    Optional<CheckoutSaga> findByKey(String key);
    Optional<CheckoutSaga> findByOrder(UUID orderId);
    <T> T locked(UUID id, Function<CheckoutSaga, T> work);
    Optional<Claim> claim(Instant now);
    boolean fenced(Claim claim, Function<CheckoutSaga, Void> work);
    record Claim(UUID id, UUID token, CheckoutSaga saga) {}
}
