---
name: payment-service
description: Use when changing payment/ payment attempts, VNPay URL/IPN/return verification, reconciliation, refund intents or payment events. Require exact money, verified provider observations and durable duplicate-safe effects.
---

# Payment — attempts, provider truth and refunds

Read [architecture](../service-architecture/SKILL.md), [idempotency](../idempotency-patterns/SKILL.md), [transactions](../transactional-patterns/SKILL.md) and [messaging](../event-driven-messaging/SKILL.md).

## Start here

Inspect `payment/src/main/java/com/abug/payment/`: `Payment`, `CreatePaymentService`, `PaymentCallbackService`, `RefundIntentService`, `RefundPaymentService`, reconciliation workers, `PaymentGateway`, `PayableOrderPort`, provider adapters and `VnPayCallbackController`. Verify the outbound Order adapter: a remote method named `lockForCallback` does not keep an Order database lock across HTTP responses.

## Preserve the good contract

- Amount/currency come from an authorized payable Order snapshot, not the browser.
- Payment attempts are scoped to the authenticated buyer and order. Keep operation-scoped idempotency keys and payload conflicts; authenticate/authorize replay too.
- Browser return is display-only. IPN/verified provider lookup is the authority for settlement; preserve current `returnView` separation.
- Callback validates provider signature and all required merchant/reference/amount/currency/status fields before mutating state. Preserve provider-specific acknowledgement semantics; do not invent status codes from memory.
- Emit payment facts via outbox with the local payment transition. An external Order update is not atomic with Payment's local transaction.

## Provider boundary

- Inspect exact VNPay canonical parameter sorting/encoding, excluded signature fields, algorithm and integer amount units against the intended provider contract. Test known fixtures; use constant-time MAC comparison where applicable.
- Use exact decimal/minor-unit conversion and explicit scale/rounding policy, never binary floating point.
- Reject conflicting transaction references/provider transaction numbers and repeated success with a different identity. Failed or late observations must not downgrade a confirmed success.
- Protect query/refund operations with timeouts and signed requests; secrets/URLs containing sensitive data stay out of logs.
- A payment URL construction may be local computation; distinguish it from an actual irreversible provider call before designing transactions/retries.

## Refund and uncertain outcome

Persist a refund intent keyed by payment/refund identity before the external effect. Track pending/in-flight/confirmed/failed/unknown outcomes according to existing state semantics. Use provider idempotency if available; otherwise query/reconcile unknown results before retrying. Enforce authorized actor, currency and cumulative refund amount ≤ confirmed captured amount under concurrency. Never mark money refunded merely because a request was queued.

Keep reconciliation durable, bounded and observable. Multiple workers need leases/fencing; state transition + outbox fact commit together. Order timeout/expiry does not prove provider failure.

## Verification

Test tampered signature, canonical encoding, amount scaling, wrong merchant/reference/currency, duplicate IPN, return-before-IPN, two successful attempts, late success, concurrent callback/refund, provider timeout after acceptance, restart before local confirmation and outbox replay. Use local provider stubs/fixtures, not real charges. Run migrations/constraints/locking tests on PostgreSQL. Separate single-service guarantees from cross-service assumptions.
