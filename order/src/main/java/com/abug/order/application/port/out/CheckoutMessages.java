package com.abug.order.application.port.out;

import com.abug.order.domain.model.CheckoutSaga;

public interface CheckoutMessages {
    void command(CheckoutSaga saga, String participant, String type, Object payload);
}
