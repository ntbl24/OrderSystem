package com.abug.inventory.infrastructure.scheduling;

import com.abug.inventory.application.port.in.ReservationUseCase;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(
        name = "inventory.scheduling.enabled", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
public class ReservationExpiryScheduler {
    private static final Logger log = LoggerFactory.getLogger(ReservationExpiryScheduler.class);
    private final ReservationUseCase reservationUseCase;

    @Scheduled(fixedDelayString = "${inventory.expiry.poll-interval:60000}")
    public void expireOverdueReservations() {
        int expired = reservationUseCase.expireOverdueReservations();
        if (expired > 0) {
            log.info("Expired {} overdue inventory reservations", expired);
        }
    }
}

