package com.abug.order.infrastructure.persistence.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.FieldDefaults;

@Entity @Table(name="checkout_quarantine",
        uniqueConstraints=@UniqueConstraint(
                columnNames={"topic","partition_id","record_offset"}
        )
)
@NoArgsConstructor
@AllArgsConstructor
@Getter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class CheckoutQuarantineEntity {
    @Id
    UUID id;
    String topic;
    @Column(name="partition_id")
    int partition;
    @Column(name="record_offset")
    long offset;
    @Column(columnDefinition="text")
    String body;
    Instant receivedAt;
    String reason;
}
