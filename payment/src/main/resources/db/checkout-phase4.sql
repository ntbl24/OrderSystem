-- Apply before enabling CHECKOUT_ENABLED; additive PostgreSQL rollout, not automatically executed.
-- Existing Hibernate ddl-auto=update installations can create the new table, but must also
-- permit REQUIRES_REVIEW in the existing payment.status check constraint.
CREATE TABLE IF NOT EXISTS payment_checkout_records (
    id varchar(200) PRIMARY KEY,
    kind varchar(20) NOT NULL,
    state varchar(30) NOT NULL,
    body text,
    fingerprint text,
    payment_id varchar(255),
    reason varchar(255),
    next_at timestamptz,
    lease_until timestamptz,
    lease_token varchar(255),
    attempts integer NOT NULL DEFAULT 0,
    version bigint NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS ix_payment_checkout_due ON payment_checkout_records(kind, state, next_at);
-- Hibernate's normal generated name. Inspect existing installation constraints before rollout
-- if schema naming conventions differ; do not drop unrelated business constraints.
ALTER TABLE payment DROP CONSTRAINT IF EXISTS payment_status_check;
ALTER TABLE payment ADD CONSTRAINT payment_status_check CHECK (status IN (
    'PENDING','AUTHORIZED','PARTIALLY_PAID','PAID','FAILED','CANCELED',
    'PARTIALLY_REFUNDED','REFUNDED','REQUIRES_REVIEW'
));
