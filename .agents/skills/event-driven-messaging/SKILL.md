---
name: event-driven-messaging
description: Use when changing OrderSystem Kafka contracts, Identity outbox, Notification inbox/workers or reliable asynchronous cross-service effects. Covers serialization, atomic intent, deduplication, leases, retries and crash recovery.
---

# Durable messaging and delivery

Read [service architecture](../service-architecture/SKILL.md), [transactions](../transactional-patterns/SKILL.md) and [idempotency](../idempotency-patterns/SKILL.md).

## Inspect the actual chain

Start at Identity `UserService` → `OutboxEventPublisher` → outbox persistence → `OutboxPublisher` → Kafka serializers → Notification listener/deserializer → inbox repository → claim worker → email provider → result update. Inspect POM, producer/consumer config and schema. Do not assume the event becomes the expected DTO because both sides use KafkaTemplate/@KafkaListener.

Current code is a partial implementation, not a guaranteed reliable reference: Notification native SQL has syntax defects, its result service does not implement the injected result port, and claimed deliveries lack restart recovery. Fix those under an explicit code task; do not silently copy them.

## Event contract

- Stable event ID, type, schema version, aggregate ID, occurred-at and correlation/causation identifiers. Minimize recipient/message PII and define retention.
- Choose one wire shape: a JSON object serialized once or a JSON string with explicit matching deserializer. Identity currently stores JSON text and sends the String payload; prove consumer compatibility with configured serialization/type headers. Do not assert incompatibility without this test.
- Consumers validate required fields/type/version and reject unsupported channels explicitly. Allow compatible additive evolution; do not rely on unrestricted polymorphic class loading.
- Test actual producer bytes/type headers and consumer conversion. A mock KafkaTemplate test is not a contract test.

## Producer outbox

1. Insert domain change and outbox intent atomically in the owning database transaction.
2. Claim a bounded batch with ownership/lease if multiple dispatchers can run; do not hold business locks during broker I/O.
3. Send with stable event ID and appropriate partition key; mark published only after broker acknowledgement.
4. Crash after ack/before mark can publish twice. Consumers must deduplicate. Preserve per-aggregate ordering when business logic requires it.
5. Bound broker waits/retries, back off, expose oldest pending age, attempts and terminal/manual-replay state. Define published-row retention.

## Consumer inbox

- Insert unique `(consumer, eventId)` with durable payload/intent before acknowledging. For a single-consumer inbox an eventId primary key can suffice.
- Apply local state changes and deduplication in the same transaction; offset acknowledgement must not get ahead of commit.
- Execute native insert syntax and schema defaults on PostgreSQL. `@CreationTimestamp` does not fill columns in a native insert.
- Poison messages: bounded retries, quarantined/DLT destination, redacted diagnostics and an authorized replay path. Do not silently swallow conversion or database failures.

## External delivery worker

Use a durable state machine such as `PENDING → PROCESSING → SENT`, with `RETRY_WAIT` and `DEAD` as deliberate additions, not an unplanned enum change.

- Claim due jobs atomically (`FOR UPDATE SKIP LOCKED` + transition in one transaction), storing lease owner/token, leaseUntil, attempt and nextAttemptAt.
- Commit claim; invoke provider outside the database transaction with explicit connect/read timeouts.
- Commit result conditionally on current lease token/state; inspect affected row count. A stale worker must not overwrite a newer attempt.
- Recover expired PROCESSING jobs. Heartbeat/lease length must account for provider latency and batch processing time.
- Retry transient failures with bounded exponential backoff/jitter; classify permanent recipient/template failures; terminal state supports investigation/replay.
- Provider accepted + local mark failed is an uncertain outcome. Use provider idempotency/status lookup where available. Otherwise document possible duplicates; an inbox does not ensure exactly-once email delivery.

## Security and acceptance

Email send capability is internal/privileged, not a public arbitrary-recipient endpoint. Restrict broker/topic access, validate content, avoid credentials/body dumps in logs.

Prove: rollback produces no outbox intent; duplicate delivery enqueues once; concurrent claims don't overlap; restart after claim recovers; provider timeout has a documented outcome; stale completion cannot overwrite new work; malformed events reach the configured terminal path; producer/consumer wire contract round-trips. Monitor backlog age, retry/DLT counts, expired leases and provider latency.
