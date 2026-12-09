package com.abug.payment.infrastructure.checkout;

import jakarta.persistence.*;
import java.time.Instant;

/** Durable inbox, operation/job, outbox and quarantine records. Payloads stay in DB, never logs. */
@Entity
@Table(name = "payment_checkout_records", indexes = @Index(name = "ix_payment_checkout_due", columnList = "kind,state,nextAt"))
public class CheckoutRecord {
    @Id @Column(length = 200) public String id;
    @Column(nullable = false, length = 20) public String kind;
    @Column(nullable = false, length = 30) public String state = "READY";
    @Column(columnDefinition = "text") public String body;
    @Column(columnDefinition = "text") public String fingerprint;
    public String paymentId;
    public String reason;
    public Instant nextAt = Instant.EPOCH;
    public Instant leaseUntil;
    public String leaseToken;
    public int attempts;
    @Version public Long version;
    protected CheckoutRecord() {}
    public CheckoutRecord(String id, String kind, String body) { this.id = id; this.kind = kind; this.body = body; }
}
