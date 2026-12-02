---
name: layered-architecture
description: Use when changing Spring controllers, application services, DTOs or adapters in OrderSystem. Improve layer responsibilities, cohesion and naming without leaking domain invariants or coupling business policy to infrastructure.
---

# Layered responsibilities

## Read first

Follow [service architecture](../service-architecture/SKILL.md), [clean code / SOLID](../clean-code-solid/SKILL.md), [package design](../package-design/SKILL.md) and the target service's business skill. Current packages/names may be corrected; layer responsibilities matter more than matching the current folder tree. Service folders are build roots; root `src/` is legacy scaffold. Inspect that service's POM, callers and tests before choosing imports or patterns.

## One consistent dependency rule

- Web/messaging adapters translate transport input to application commands and output to DTOs.
- Application use cases authorize the actor, load state, orchestrate domain behavior and own local transaction boundaries.
- Domain objects protect business invariants and valid state transitions. Application services do not duplicate those rules.
- Persistence/external adapters implement application-owned ports. Do not inject Spring Data repositories, Feign clients or Socket.IO servers into a hexagonal use case.
- For an intentionally simple layered CRUD module, direct service-to-repository access is acceptable. Do not introduce interface/implementation pairs for every class merely to imitate hexagonal packaging.

## Web boundary

- Controllers stay thin: parse, `@Valid`, map to command, call use case, map result. Never return persistence entities or password-bearing domain objects.
- Request types must not become domain factory parameters. Map request → application command → domain arguments.
- Separate self-service updates from administrative role/permission updates. Never accept owner identity or authorities as trusted client input.
- UUID opacity is not authorization. Check ownership/role inside the use case or an access policy shared by entry points.
- Use the existing `ApiResponse.success/error` and `ErrorCode` contract. Do not silently introduce `ok()`, a new envelope or a second version prefix.
- Centralize HTTP exception mapping; do not swallow failures. A transport-specific catch is appropriate when translating an external protocol, not forbidden categorically.

## Application boundary

- Constructor injection; focused use cases rather than a god service or arbitrary one-service-per-entity rules.
- Prefer commands/results independent of Servlet, MultipartFile, Spring Resource, provider SDK and socket types. Translate streaming uploads in the web adapter with explicit stream lifecycle/size metadata when changing that flow.
- Mapping may use static factories or dedicated mappers; choose by complexity, not a requirement that every mapping needs a bean or stream.
- Name ports by capability (`CurrentUserPort`, `EmailPort`, `MessageDeliveryPort`), not implementation technology.
- Only retry operations whose effects are safe; use bounded policies and fresh transactions. Never retry every service method by default.

## Configuration and clean code

- Configuration is a composition root and may wire application beans. Business decisions do not belong in configuration.
- Prefer validated `@ConfigurationProperties` for related settings. Reuse Boot-managed JSON/HTTP components; verify Jackson 2 versus 3 at actual dependency boundaries.
- Remove copy-paste routes/error codes, unused dependencies and misleading package declarations in touched code. Do not turn cleanup into unrelated migrations.
- Log operation IDs and outcomes, not tokens, passwords, provider keys or message bodies.

## Acceptance

Show the path adapter → use case → domain/port → adapter, actor policy, transaction owner and failure outcome. Add behavioral tests at the lowest level that proves each guarantee; security and database semantics require more than mocked happy paths.

Existing Java examples/templates are illustrative single-database sketches, not drop-in project code. In particular, an inventory call in an old example participates in the order transaction **only if it really uses the same database/transaction manager**. Remote inventory needs durable coordination; see [transactions](../transactional-patterns/SKILL.md).
