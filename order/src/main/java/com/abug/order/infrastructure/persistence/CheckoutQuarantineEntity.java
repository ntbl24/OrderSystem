package com.abug.order.infrastructure.persistence;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import lombok.NoArgsConstructor;

@Entity @Table(name="checkout_quarantine",uniqueConstraints=@UniqueConstraint(columnNames={"topic","partition_id","record_offset"}))
@NoArgsConstructor
public class CheckoutQuarantineEntity {
    @Id UUID id;
    String topic;
    @Column(name="partition_id") int partition;
    @Column(name="record_offset") long offset;
    @Column(columnDefinition="text") String body;
    Instant receivedAt;
    String reason;
}
