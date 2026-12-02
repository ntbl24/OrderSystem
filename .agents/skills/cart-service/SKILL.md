---
name: cart-service
description: Use when changing cart/ buyer cart creation, item quantities, catalog repricing, cart access or checkout handoff. Treat cart prices as provisional and never reserve stock merely by adding to cart.
---

# Cart — buyer-owned shopping intent

Read [architecture](../service-architecture/SKILL.md) and [Product](../product-service/SKILL.md).

## Start here

Inspect `cart/src/main/java/com/abug/cart/`: `Cart`, `CartAccessService`, create/update/command/query services, `CartPricingService`, `ProductCatalogPort`, persistence and controllers. Current pricing refresh makes a catalog call per item; do not multiply that pattern in new batch flows. There is no proven end-to-end checkout coordinator simply because the old root scaffold has one.

## Policy and invariants

- Derive buyer identity from authenticated context. Apply `CartAccessService`/equivalent on every read, update, delete, clear and checkout handoff. A provided userId must be authorized, not trusted.
- Define active-cart uniqueness per buyer and enforce it in the database; handle concurrent create deterministically.
- Positive quantities, bounded quantity/item count, no overflow and a documented remove/zero policy. Merge duplicate product IDs by explicit domain behavior.
- Do not trust request title, seller, price, subtotal or currency. Obtain catalog snapshots from Product, preserve exact currency arithmetic and define mixed-currency/mixed-seller support before accepting it.
- Cart is not an inventory hold or a price guarantee. Mark unavailable/deleted products and stale prices according to a documented policy; revalidate at order placement.

## Concurrency and failures

- Preserve optimistic version through mapper round trips or use deliberate locking. Two simultaneous updates must not silently lose items.
- Use absolute desired quantity commands where practical; retrying an additive command can increment twice. If additive behavior is required, scope idempotency to buyer + operation + key.
- Catalog calls have timeouts and translated failure semantics. Do not convert a provider outage into zero price, missing product or a successful empty cart.
- When adding a batch API, preserve per-product error semantics and avoid mutable iteration that modifies the same collection being traversed.
- Remote calls inside a local cart transaction are not atomic with Product. Keep transaction/lock duration bounded.

## Checkout handoff target

Read cart ownership/version and request authoritative pricing/reservation through explicit ports. A durable order/checkout workflow owns reservation compensation and retries, not the cart controller. Clear only after durable successful handoff, and do not erase items added concurrently after the snapshot; use versioned/selected-item removal or conflict semantics.

## Verification

Test other-buyer access, duplicate create, simultaneous item changes, unavailable product, changed catalog price, provider timeout, quantity bounds, repeated additive commands and checkout-versus-new-item races. Prove database uniqueness/version behavior with PostgreSQL and catalog wire mapping with a local stub. Never claim order/payment integration until the actual service-to-service path is exercised.
