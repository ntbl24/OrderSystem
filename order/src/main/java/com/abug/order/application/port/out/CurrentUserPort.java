package com.abug.order.application.port.out;

import com.abug.order.domain.valueobject.UserId;

public interface CurrentUserPort {
    UserId currentUserId();
}
