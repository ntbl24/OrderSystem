---
name: fulfillment-service
description: Use when changing fulfillment/ fulfilment creation, fulfillment transitions, tracking, fees, carrier labels or order-to-fulfillment integration. Do not confuse shipping state with order/payment authority.
---

# Fulfillment — fulfilment and carrier observations

Read [architecture](../service-architecture/SKILL.md), [Order](../order-service/SKILL.md), [idempotency](../idempotency-patterns/SKILL.md) and [messaging](../event-driven-messaging/SKILL.md).

## Start here

Inspect `fulfillment/src/main/java/com/abug/fulfillment/`: `Fulfillment`, `FulfillmentDetails`, `TrackingNumber`, create/update/command/query services, `FulfillmentCommandMapper`, repositories and controller. Current services include String status inputs and copied PRODUCT_NOT_FOUND errors; inspect actual transitions and do not reproduce those defects in new work. Real carrier integration and automatic Order fulfilment must be demonstrated, not inferred from fee/label methods.

## Policy and invariants

- Fulfillment owns fulfilment state, parcel/carrier/tracking identifiers and shipping observations. Order decides fulfilment eligibility; Payment decides settlement.
- Authenticate buyer/seller/operations/service actor. Buyer reads only their fulfillments; seller scope must match the order's seller; only authorized fulfilment actors advance operational state.
- Receive trusted order/fulfilment identity and a purchase-time shipping-address snapshot. Do not trust a caller-supplied arbitrary owner/order pairing.
- Define one-fulfillment-per-order versus split fulfillments before adding uniqueness. Deduplicate using the chosen fulfilment identity, not an assumption that prohibits legitimate partial fulfilment.
- Encode allowed transitions, e.g. created → ready → handed over → in transit → delivered, with explicit cancel/failure/return rules. These names are illustrative: preserve current public states until a migration is approved.
- Prevent backward transitions from delayed tracking observations; delivered/cancelled terminal semantics and permitted corrections require explicit policy/audit.
- Address edits are limited to pre-dispatch stages; fee/weight/dimensions/currency are validated exactly and personally identifying address data is minimized in responses/logs.

## Carrier boundary and recovery

Use a carrier port/ACL with provider DTO mapping, timeout and error classification. Label/tracking creation can be an external side effect: persist durable intent, stable idempotency reference and observed outcome. A local rollback cannot uncreate a label. Treat ambiguous timeouts as reconciling work; never blindly purchase another label.

Authenticate carrier webhooks/signatures before accepting observations, deduplicate provider events, and use provider sequence/event time with tie-breaking rules. Publish fulfilment facts via outbox. Define compensation when Order cancels after carrier acceptance; cancellation can fail and needs recovery/manual action.

## Verification

Test unauthorized buyer/seller, duplicate create/webhook, invalid transition, stale tracking event, cancellation after dispatch, invalid address/fee, split-fulfilment identity, carrier accepted + local failure and worker restart. Prove local constraints/locking and provider contract separately; do not call a generated label string proof of carrier integration.
