---
name: service-architecture
description: Use when designing or reviewing OrderSystem service boundaries, cross-service workflows, architecture choices or production-readiness. Start here before applying layered, hexagonal, DDD, transaction or service-specific skills.
---

# OrderSystem service architecture

## Establish reality before design

1. Read root README, target service POM, entry points, ports, domain, persistence, security and tests.
2. Work in service directories. Root `src/` and root POM are historical monolith scaffold, not the active service reference.
3. Separate **implemented**, **defective/incomplete**, and **proposed** behavior. A package name or annotation is not proof of a guarantee.
4. Build/test with the target service's wrapper or installed Maven; report exact command and skipped integration checks. Never claim a template was compiled without compiling it.

## Choose the smallest adequate architecture

- Layering describes responsibilities; hexagonal describes dependency direction; DDD protects business invariants. They are complementary, not competing mandatory frameworks.
- Treat current folders/names as implementation history, not an architecture constraint. Improve package layout, naming, responsibility and port ownership when a concrete cohesion/dependency/testability benefit justifies it. Follow [package design](../package-design/SKILL.md) for structural refactoring; source paths in business skills are navigation hints, not frozen boundaries.
- Apply [clean code / SOLID](../clean-code-solid/SKILL.md) to every design/review: cohesive responsibilities, substitutable adapter contracts, narrow interfaces and policy-owned dependencies. Do not turn SOLID into mandatory interfaces for every class.
- Rich state machines (order/payment/stock) merit domain behavior. Notification orchestration does not need invented aggregates just for symmetry.
- Do not add CQRS infrastructure, an event bus, shared framework module, Saga engine or event sourcing without a concrete need and migration plan.
- Each service owns its data and writes. Shared datasource configuration does not establish database-per-service. No cross-service JPA relationships, direct repository imports or assumed cross-database locks.
- Shared contracts may contain versioned DTOs/envelopes, not mutable aggregates, entities, secrets or business orchestration.

## Principles, choices and compatibility

- Required properties: enforced authorization/invariants, explicit transaction and failure semantics, cohesive ownership, intentional dependency direction and no accidental cycles. Folder spelling alone enforces none of these.
- Choices to justify: package-by-feature versus package-by-layer, `adapter` versus `infrastructure`, inbound interface granularity, rich versus simple models, sync versus async coordination. There is no single universal Spring folder tree.
- Existing code must be understood, not obeyed uncritically. Preserve correct external/data contracts by default, not vulnerabilities or accidental internal structure. Intentional contract changes need migration/consumer/rollout tests; internal renames need caller, scan, serialization and build verification.
- Prefer incremental refactoring around the capability being changed. Broader architecture work may reorganize a service when explicitly in scope; do not restrict it to cosmetic edits just because current names exist.
- Recommend one suitable design with trade-offs and evidence. Do not claim compliance with clean architecture/SOLID merely because classes have been moved or annotated.

## Required design output for a change

State briefly:
- Actor and authorization policy, including object ownership and internal callers.
- Source of truth for identity, price, stock, payment outcome and shipment state.
- Invariants and allowed state transitions.
- Local transaction boundary, uniqueness/concurrency mechanism and remote effects.
- Duplicate, timeout, crash and partial-success behavior; durable recovery owner.
- Compatibility, migrations, tests and operational signals.
- For structural refactoring: the smell being corrected, proposed responsibility/package ownership, affected dependency edges and runtime wiring, and the checks that prove the change. A new tree alone is not a design justification.

## Service map and skills

| Service | Ownership | Business/edge skill |
|---|---|---|
| identity | Credentials, JWT, role/permission | Security baseline below; do not copy unrestricted user updates |
| chat-service | Membership, persisted messages, socket sessions | Membership on read/write, authenticated socket lifecycle, bounded history |
| notification | Delivery intent and provider delivery state | [Messaging](../event-driven-messaging/SKILL.md) |
| file-service | Media bytes, metadata and access policy | Explicit public/private classification, bounded validation, orphan recovery |
| product | Catalog and stock reservation ledger | [Product](../product-service/SKILL.md) |
| cart | Buyer-owned cart and provisional catalog snapshot | [Cart](../cart-service/SKILL.md) |
| order | Order snapshot and business lifecycle | [Order](../order-service/SKILL.md) |
| payment | Payment attempts, verified observations, refund | [Payment](../payment-service/SKILL.md) |
| fulfillment | Fulfilment, tracking and carrier integration | [Fulfillment](../fulfillment-service/SKILL.md) |
| customer | Personal/public customer data and avatar reference | [Customer](../customer-service/SKILL.md) |
| api-gateway | Routing and edge authentication, not business policy | [Gateway](../api-gateway-service/SKILL.md) |

The business skills describe target guardrails, not a claim that all those guarantees already exist. Identity/Profile provisioning and checkout orchestration must be verified end-to-end; do not invent an existing flow.

## Security baseline

- JWT parsing is not validation. Verify signature, allowed algorithm, issuer/audience, required claims/time and revocation policy at each trust boundary. Existing parse-only decoders are defects, not examples.
- Gateway verification alone is insufficient where services/socket ports are reachable directly. Authenticate internal callers and authorize operations in the owning service.
- Separate self-service fields from admin authority changes. Use authenticated actor IDs, not client-supplied owners.
- No public arbitrary email delivery; no tokens/credentials in logs. Make media visibility an explicit product decision.
- Keys come from secret configuration; use least privilege and planned rotation. Prefer asymmetric verification when distributing verification to many services, but do not silently replace the current token contract.

## Reliability and operations

- No distributed atomicity from local `@Transactional`. Use durable intent + idempotent remote operations + reconciliation/compensation when required.
- Claim worker jobs atomically, use leases/fencing for recovery and bounded retries with terminal state. A permanent `PROCESSING` row is not recovery.
- Version event envelopes and validate the actual producer → broker → consumer wire representation. Design for at-least-once, not claimed exactly-once email/payment effects.
- Bound payloads, pages, batch sizes, stream memory, timeouts and retry budgets. Avoid per-item remote calls when batch APIs exist or are being introduced.
- Observe request/event correlation, queue age, retry count, lease expiry, provider latency and failure classes. Never include raw sensitive payloads in telemetry.

## Definition of done

Use case/invariant tests + negative authorization + real-store constraints/concurrency tests + wire/provider contract tests as relevant. Compile/startup checks matter: a worker depending on an unimplemented port can fail before business tests run. Record evidence and untested assumptions. Do not treat green Mockito tests as proof of SQL validity, security configuration or crash recovery.
