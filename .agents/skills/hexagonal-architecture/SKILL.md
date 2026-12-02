---
name: hexagonal-architecture
description: Use when evolving OrderSystem application/domain/infrastructure boundaries, ports, use cases or adapters. Keep dependencies inward and choose abstraction by business capability rather than generating boilerplate.
---

# Ports and adapters

Read [service architecture](../service-architecture/SKILL.md), [package design](../package-design/SKILL.md) and [clean code / SOLID](../clean-code-solid/SKILL.md). Preserve correct external/data contracts by default, not existing folder names. Refactor internal structure when it improves cohesion/dependency direction; plan explicit migration for intentional contract changes.

## Dependency direction

```text
infrastructure/web, messaging, scheduling → application/port/in
application/usecase → domain + application/port/out
infrastructure/persistence, external, security → application/port/out + domain
```

- `domain/`: business behavior, immutable IDs/value objects, transition guards; no Spring/JPA/Mongo/HTTP/provider dependencies.
- Recommended default: `application/port/in/` for use cases and `application/port/out/` for capabilities they consume. A cohesive `application/usecase` package or a domain-owned repository contract is also valid when dependency/ownership semantics justify it. Avoid naming-driven moves; interface types must not pull transport/framework details inward.
- `application/usecase/`: Spring services and local transaction boundaries are allowed. Domain policy remains framework-free.
- `infrastructure/`: controllers/listeners/workers, repository implementations, JPA entities/Mongo documents, security context readers, provider clients, socket delivery, configuration.
- Keep external/provider DTOs in adapters. Map to application snapshots with explicit missing/timeout/error semantics.

## What deserves a port

Use a port at persistence, current actor/clock where determinism matters, remote catalog/profile, storage, signing/verification and message delivery boundaries. A small pure mapper does not need an interface. Keep a cohesive use case interface when command/query separation helps callers; do not proliferate one-method wrappers without a boundary.

Examples grounded in this repo:
- Reuse the `CurrentUserPort` approach; do not read `SecurityContextHolder` inside domain/use cases.
- File upload currently exposes `MultipartFile` and download exposes `Resource` beyond web. Treat this as boundary debt, not the template for new ports. Prefer a bounded stream/metadata command and adapter-owned HTTP resource mapping.
- Chat's `SendMessageService` currently injects `SocketIOServer` and a concrete delivery service is called from message creation. Evolve to `MessageDeliveryPort` implemented in infrastructure; do not clone that dependency direction.
- Use application read models rather than whole mutable aggregates in websocket payloads and persistence documents when evolving those mappings.

## Persistence fidelity

Round-trip IDs, version, timestamps and all invariant-bearing state. Reconstitution restores stored state without emitting new events. Creation validates new state. Do not reset a version or regenerate an ID while mapping an update; test stale-write detection against the real store.

For MongoDB, single-document atomicity is not a multi-document transaction. Prove replica-set/transaction-manager configuration before claiming transactional guarantees. For JPA, domain models and persistence entities remain separate in services already using that split.

## Durable effects

Local `@Transactional` does not include HTTP, filesystem, Kafka or socket delivery. Required effects need durable intent/outbox, idempotency and recovery; ephemeral socket delivery can be best effort if persisted history is the documented source of truth. See [messaging](../event-driven-messaging/SKILL.md).

## Verification

- Unit-test use cases through owned ports, and invariants directly without Spring.
- Adapter tests prove mappings, real database constraints/locks and serialization contracts.
- Security tests prove direct service access and alternate entry points cannot bypass actor policy.
- If adding architecture tests, prohibit domain → Spring/JPA/Mongo and application → infrastructure imports. Document existing exceptions instead of pretending the whole repo is already compliant.

Java files under `examples/` and `templates/` are illustrative fragments, not compiled production templates. Their historical `domain port` naming means an inward-owned interface; choose its location by ownership and dependency direction, not by copying either the example or the current tree. Any inline inventory reservation assumes a shared local transaction; never infer distributed atomicity from it.
