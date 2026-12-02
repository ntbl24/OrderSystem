---
name: clean-code-solid
description: Use when designing, implementing or reviewing Java service responsibilities, interfaces, naming, dependency direction, error handling or refactoring in OrderSystem. Apply SOLID, cohesion, KISS, DRY and YAGNI with behavioral evidence rather than mechanical rules.
---

# Clean code and SOLID

Read [service architecture](../service-architecture/SKILL.md) and [package design](../package-design/SKILL.md). Existing code is evidence to inspect, not a design standard to preserve blindly. These principles guide trade-offs; they do not guarantee correctness without tests and review.

## SOLID as observable design properties

| Principle | Apply | Evidence / failure signal |
|---|---|---|
| SRP — Single Responsibility | Group code by one cohesive business capability and its reason to change. Separate transport, business policy and external delivery. | A provider SDK change should not modify domain rules; a role policy change should not modify email transport. A small class can still mix responsibilities; a large cohesive class is not automatically wrong. |
| OCP — Open/Closed | Isolate a demonstrated variation behind a stable contract, e.g. carrier/provider integration. Keep a simple enum switch for a closed set of domain transitions. | Adding a supported provider should not rewrite payment invariants. Do not invent plugin frameworks or eliminate every switch for hypothetical extensibility. |
| LSP — Liskov Substitution | Every adapter must honor the port's preconditions, return semantics, invariants and failure contract. Prefer composition over inheritance that changes those semantics. | A repository adapter must not return null where Optional is promised, silently ignore writes, or turn provider timeout into not-found. Use common contract tests where implementations should be substitutable. |
| ISP — Interface Segregation | Expose cohesive operations needed by callers. Split independent capabilities when authorization, lifecycle or clients differ. | A read-only client should not require refund/admin methods; no unsupported-operation stubs. Do not split every method into a separate interface by default. |
| DIP — Dependency Inversion | Business policy owns the capabilities it consumes; technology adapters implement them. Wire concrete implementations at the composition root. | Domain/application policy should not import Feign, Socket.IO, provider DTOs or concrete persistence adapters in a hexagonal module. Constructor injection alone does not establish DIP. |

Port contracts should state identity/ownership scope, missing-data behavior, conflict semantics, idempotency, ordering and relevant failure modes. For example, `findById` may return empty for missing data, but a database outage must propagate as an infrastructure failure; it must not pretend the object does not exist.

## Naming and cohesion

- Use business language: `ReserveStock`, `VerifyPaymentNotification`, `ChangePassword`, `AssignRoles`. Names must reveal effects, actor and scope where ambiguity matters.
- Avoid unrelated methods accumulated in `Manager`, `Helper`, `Utils`, `CommonService` or a generic `update` operation. Rename/extract by actual responsibility, not just by replacing suffixes.
- An HTTP controller handles HTTP; a Kafka listener handles messages; a provider adapter implements external integration. Their names/packages must reflect that role.
- Keep one level of abstraction per method; extract a step when it expresses a meaningful concept, not merely to meet a line limit. Avoid chains of wrappers that only rename the same call.
- Prefer explicit parameters/value types over positional booleans, magic strings and ambiguous primitive IDs. Do not force a wrapper type for every scalar.

## KISS, DRY and YAGNI

- Start with the smallest design that protects current invariants and failure handling. Do not generate interface + implementation + abstract base + factory for every operation.
- DRY applies to duplicated knowledge/policy, not merely similar syntax. Two independent services may deliberately have similar DTOs rather than share a release-coupled business model.
- Extract common code only when semantics and change ownership are genuinely shared. Avoid a shared `common` module that imports all services or couples unrelated deployments.
- Avoid flag-driven APIs that mix authorization/transaction paths. Separate self password change and admin authority assignment rather than `updateUser(..., isAdmin)`.
- Prefer composition and narrow policy objects to deep inheritance and generic CRUD base services that bypass domain rules.

## State, validation and errors

- Protect invariants at the domain/application boundary used by every entry point. HTTP validation is additional input hygiene, not the sole business guard.
- Favor immutable commands/results and defensive collection copies; distinguish create from reconstitute. Preserve identity, version and timestamps on persistence round trips.
- No silent catch, fake success, null sentinel for an outage, or blanket catch translating every error into 401. Map external errors once at their boundary while preserving causes internally.
- Use domain-specific exceptions/error codes where callers need a policy decision. Never expose raw SQL/provider errors, credentials or personal payloads to clients/logs.
- Make side effects visible in names and contracts. Queries should not unexpectedly charge, send email or mutate business state. An intentionally side-effecting read needs explicit documentation and a design justification.
- Close owned streams/resources deterministically; specify who owns stream lifetime. Bound memory, payloads, pages and retries.

## Refactoring workflow

1. Identify a concrete smell, affected capability and current behavior/security policy.
2. Add/identify behavioral tests, including forbidden operations and failure paths. Do not lock a known vulnerability into the desired contract.
3. Make a cohesive change: rename/move/extract/invert dependencies as needed, updating all callers and wiring. Follow [package design](../package-design/SKILL.md) for structural moves.
4. Re-run relevant tests/compile/startup checks; compare dependency direction, readability and complexity before/after. Avoid tests tied to private method names or arbitrary class counts.
5. Report guarantees proved, residual risks and tests not executed. Architecture/test tooling can enforce selected constraints, not all of SOLID automatically.

## Review checklist

- [ ] Responsibilities and names match the business capability; no transport/provider policy leaking into core behavior.
- [ ] Interfaces are cohesive and contracts substitutable, with no artificial unsupported operations.
- [ ] Dependency direction is intentional; no cycles or service-to-service persistence imports.
- [ ] Invariants and authorization cannot be bypassed through another entry point.
- [ ] Refactoring reduces a stated problem without speculative abstraction or a new god/common module.
- [ ] Error, concurrency, idempotency and resource ownership behavior remain explicit and tested where relevant.
- [ ] No mechanical mandates for method length, class size, stream usage, inheritance or number of interfaces masquerade as clean code.
