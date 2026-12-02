---
name: package-design
description: Use when choosing, renaming, moving or splitting OrderSystem packages/classes/modules, correcting folder naming or reducing coupling. Design by capability and dependency direction rather than treating existing folders as fixed architecture.
---

# Package and module design

Read [service architecture](../service-architecture/SKILL.md) and [clean code / SOLID](../clean-code-solid/SKILL.md).

## Principles versus conventions

**Required design properties:** cohesive ownership, explicit dependencies, no unintended cycles, no unauthorized cross-boundary access, and correct build/runtime wiring. Security and data invariants must remain enforced.

**Conventions, not universal laws:** `infrastructure` versus `adapter`, `port/in` versus `usecase`, package-by-feature versus package-by-layer, and class suffixes. Choose one coherent vocabulary per bounded context. A physical directory named `domain` does not prove a domain boundary; imports and behavior do.

Existing layout is a starting point, not an immutable constraint. A structure/naming refactor is allowed when it improves responsibility, discoverability, dependency direction or testability. State the concrete benefit and keep the scope cohesive; cosmetic consistency alone rarely justifies a repository-wide move.

## Select a layout

- Organize service roots by bounded context and independent deployability. Folder names need not be perfectly uniform to work; prefer consistent service naming when deliberately reorganizing builds/tooling.
- For a small single-capability service, top-level `domain/application/adapter` or `domain/application/infrastructure` is sufficient.
- When several cohesive capabilities exist inside a service, prefer capability-first packages with local layers. Do not mechanically create one package per database entity.
- Keep cohesive code close; introduce another module when it enforces a meaningful dependency/lifecycle boundary, not merely to reduce directory length.

Illustrative capability-first structure, **not a mandatory tree or a command to move current files**:

```text
com.example.identity
  account/
    domain/
    application/
      usecase/
      port/out/
    adapter/
      in/web/
      out/persistence/
  authentication/
    application/
    adapter/in/web/
    adapter/out/token/
  configuration/
```

Ownership boundaries must be decided before adopting this example: account credentials, role policy and authentication may share invariants. Split by actual change/dependency patterns, not by copying this tree. Ports can live in `application/port/in` or a cohesive `application/usecase` package; domain-specific repository contracts can live in domain when that is the chosen dependency model. Never relocate interfaces mechanically without inspecting their types and consumers.

## Naming by role

- Use Java lowercase package names; folder and `package` declaration must agree. Correct misspellings such as `adpater` when refactoring that area.
- Prefer `NotificationListener` under a messaging inbound adapter to `NotificationController` under web when it consumes Kafka.
- Prefer `SocketMessageDeliveryAdapter` implementing an application delivery port over a Socket.IO-dependent application `SendMessageService`.
- Put security-context/token verification adapters in the appropriate infrastructure/security boundary; domain authorization policy remains business behavior, not a framework filter.
- Prefer `adapter/out/email/brevo` or an equivalent cohesive integration package to an undifferentiated `external/httpclient` containing every provider.
- `configuration` is a composition root and may wire application beans; it must not become a home for business rules. Put only truly cross-capability technical policy in a shared package.
- Prefer role-revealing names (`ChangePasswordUseCase`, `AssignRolesUseCase`, `ClaimDeliveries`) over a blanket rename of every class to `*ServiceImpl`.

These are recommendations to assess during a code task, not claims that those moves have already happened.

## Contract and migration boundary

An internal package rename is not inherently an API change, but can affect reflection, serialized type names, JPA entity names, component scans and tooling. Preserve correct public behavior by default; existing insecure behavior must be corrected, not protected as compatibility.

For structural changes:
1. Map imports/callers and desired dependency graph; identify any cycle the move exposes.
2. Identify runtime references: component/entity/repository scans, configuration imports, Feign clients, security wiring, exception mapping, serializers/Kafka type headers, reflection/native-image metadata and resources.
3. Move/rename a coherent slice and update Java packages, imports, tests, build modules, scripts, CI, Compose paths and documentation as applicable. Use IDE/compiler-assisted refactoring where available.
4. Avoid FQCN as a public event schema. If existing Kafka type headers or stored data reference old classes, add an explicit compatibility mapping/migration rather than silently breaking replay.
5. Compile target service and affected consumers; run startup, behavioral/contract tests and architecture checks. For domain/persistence moves, verify mappings and schema naming did not change unintentionally.
6. Separate package-only cleanup from intentional API/event/schema changes in the explanation. External/data/deployment contract changes need an explicit migration/rollout plan and task scope; never delete legacy code/data merely because it looks unused without checking references and authorization.

## Enforcement and acceptance

Use package visibility and explicit module boundaries where practical. Add ArchUnit or equivalent dependency tests when the project can maintain them: no cycles, no core → adapter imports, no direct cross-service persistence access. Assert intended dependencies, not one universal folder spelling. Baseline legacy exceptions with a rationale and prevent new violations rather than claiming immediate whole-repo compliance.

Acceptance: explain why discoverability/cohesion/dependency direction improved, show affected entry points still work, and report compile/tests not executed. All source paths in other skills are current navigation hints, not a prohibition on improving those paths; update those hints when source is moved.
