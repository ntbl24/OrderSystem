---
name: order-service
description: Use when changing order/ placement, immutable order snapshots, buyer/seller access, payment events, cancellation, expiry or inventory settlement. Preserve separate order, payment and reservation state machines.
---

# Order — commercial lifecycle

Read [architecture](../service-architecture/SKILL.md), [Product](../product-service/SKILL.md), [Payment](../payment-service/SKILL.md), [transactions](../transactional-patterns/SKILL.md) and [messaging](../event-driven-messaging/SKILL.md).

## Start here

Inspect `order/src/main/java/com/abug/order/`: `Order`, `OrderStatus`, `PaymentStatus`, `ReservationStatus`, `PlaceOrderService`, `OrderAccessService`, `PaymentEventService`, `InventorySettlement`, expiry/update services and outbound adapters. Trace who invokes `PlaceOrderUseCase`: its command already contains snapshots/subtotal, which must come from a trusted boundary, not an unchecked public body. Do not copy checkout from root legacy `src/` and claim it is deployed.

## Invariants and authority

- Order owns immutable purchase-time product/price/currency/address snapshots and lifecycle. Product owns current stock/catalog; Payment owns provider observations; Shipment owns carrier tracking.
- Authenticate buyer/seller/admin and enforce object scope for every query/mutation. Internal payment events require an authenticated producer and validated event contract.
- Recompute/validate totals from authoritative lines; quantities positive, exact money/currency, no silent rounding. Decide multi-seller splitting and shipping fee ownership before adding checkout orchestration.
- Keep order, payment and reservation states separate. Use behavior methods/explicit transitions; do not replace existing enums with free-form statuses or infer payment from a redirect.
- Cancellation/expiry cannot silently undo a confirmed payment. Late successful payment follows explicit review/refund policy; never simply discard it.

## Durable workflow target

1. Persist pending order/workflow state and outgoing reservation command in one local transaction.
2. Product handles reserve/settle by stable reservation ID, with payload validation and deduplication.
3. Persist confirmed outcome and next intent atomically. Timeouts retain an unknown/reconciling state; compensate confirmed holds through durable release commands.
4. Consume verified payment/refund events idempotently and guard concurrent expiry/cancel transitions with locks/version.
5. Emit downstream fulfilment intent only after the order is eligible and durable; Shipment deduplicates by fulfilment identity.

Current `PaymentEventService` calls remote inventory while holding an Order transaction. This is not a distributed transaction. Product success followed by Order rollback must be safe to retry/reconcile before this can be called reliable. Never solve that solely with an Order-side reservation flag.

## Compatibility and verification

Preserve existing API IDs/enums and event versions; transitions requiring new states or durable intent need migrations and replay compatibility. Inject a clock for deadline tests and define the precise expiry comparison/time zone.

Test duplicate/conflicting payment event, wrong amount/currency/payment ID, late payment after expiry, cancel-versus-payment race, remote stock success + local failure, restart during compensation, repeated refund/return and other-buyer/seller access. Use real-store contention tests plus Product/Payment event contract tests. Mark checkout and fulfilment paths unverified until exercised across active services.
