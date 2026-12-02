---
name: product-service
description: Use when implementing or reviewing product/ catalog, seller product commands, stock reservation, consume/release/return operations or internal stock APIs. Not the legacy root product module.
---

# Product — catalog and stock ownership

Read [architecture](../service-architecture/SKILL.md), [DDD](../domain-driven-design/SKILL.md), [transactions](../transactional-patterns/SKILL.md) and [idempotency](../idempotency-patterns/SKILL.md).

## Start here

Inspect `product/src/main/java/com/abug/product/`: `domain/Product`, application `ProductStockService`, create/update/query services, `ProductRepository`, and web `InternalProductController`. Trace stock port callers in Order before changing contracts. Current reserve/settle uses sorted product locking and aggregate quantities; it is not by itself an order-scoped reservation ledger.

## Ownership and invariants

- Product owns catalog price/currency, seller association, sellability and stock truth. Cart prices are provisional; checkout/order snapshots come from a trusted catalog/reservation result.
- Seller may mutate only their own products; admin privileges are explicit. Internal reserve/settle endpoints require authenticated service capabilities, not merely an internal-looking path.
- Validate positive quantities before aggregation; prevent overflow and reject empty/invalid requests. Money is exact decimal with currency; never accept buyer-supplied authoritative prices.
- Define whether stock means on-hand or available. For a held-stock model enforce `available = onHand - held >= 0`; consume/release/return must respect their prior state and cannot mint stock.
- Product deletion/disable prevents new reservations without making already-held reservations impossible to settle. Choose and test that policy.

## Reservation protocol to establish

- Persist an order/reservation ID, canonical item quantities and state in Product's database. Enforce unique identity and legal `HELD → CONSUMED/RELEASED` and permitted return transitions.
- Same reserve ID + same request returns the original result; different payload conflicts. Repeated settle is a no-op/replay, not a second stock mutation. A RELEASE after CONSUME must not be treated as a new action.
- Lock products in deterministic order; update stock and reservation ledger atomically. Retain constraints as the final concurrency guard.
- A timeout may mean reservation succeeded. Caller retries with the same ID and reconciles; local Order rollback cannot undo Product's HTTP transaction.
- Define reservation expiry authority and reconciliation with Order; do not independently expire holds while payment can still consume them without a race policy.

These are target guarantees; adding a ledger needs schema/contract migration, not just a service-method precheck.

## Query and verification

Use bounded pages/projections, seller/sellability filters and indexes; avoid loading every product or per-item HTTP lookups when introducing batch catalog access.

Test concurrent buyers competing for last stock, duplicate reserve/settle, conflicting payload, mixed-product rollback, quantity overflow, disable-after-reserve, expiry-versus-consume and unauthorized seller/internal calls. Use PostgreSQL to prove locks/uniqueness and a contract test with Order to prove stable reservation identity. Report unresolved cross-service coordination rather than claiming exactly-once stock updates.
