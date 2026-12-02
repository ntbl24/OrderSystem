---
name: api-gateway-service
description: Use when changing api-gateway/ WebFlux routes, public-path rules, bearer introspection, upstream errors, edge limits or identity propagation. Gateway is an edge adapter, not an owner of business authorization.
---

# Gateway — routing and edge trust

Read [architecture](../service-architecture/SKILL.md) and [security](../spring-security-jwt/SKILL.md).

## Start here

Inspect `api-gateway/src/main/`: `AuthenticationFilter`, `SecurityConfig`, `IdentityService`, `IdentityClient`, WebClient configuration and `resources/application.yaml`. Public prefix is `/api/v1`; routes currently use `StripPrefix=2`. Resolve each upstream context path before editing. Do not transplant Servlet security/JPA transactions into this reactive service.

## Trust and routing rules

- Gateway authenticates at the edge; owning services still validate credentials and enforce owner/membership/admin policy. Direct ports and Socket.IO are separate exposure paths.
- Public exceptions are explicit method + path capabilities, not a broad `/auth/**` or all-method wildcard. Arbitrary notification sending must not be public.
- Parse bearer syntax safely (`Bearer` scheme + nonempty credential), reject malformed/duplicate ambiguous authorization input with controlled status. Avoid substring operations before length/scheme validation.
- Treat route, StripPrefix and upstream context-path changes as contract changes. Test exact forwarded path/query and Authorization forwarding for every affected service.
- Strip untrusted client identity/role headers before adding any trusted internal identity. Plain headers are not authentication; downstream must validate a token or authenticated service channel.
- Do not proxy internal admin/stock/payment capabilities publicly by accident. Explicit policy and downstream authentication are both required.

## Reactive reliability

- Use WebClient/reactive chain; no `.block()`, JDBC, sleeps or synchronous remote client on the event loop.
- Bound introspection connect/read/overall timeout and concurrency. Failure must fail closed without pretending Identity downtime is invalid credentials: distinguish 401 from 502/503 under the established error contract.
- If caching introspection is introduced, bound by token lifetime and revocation requirements, protect cache keys and do not cache errors as active tokens. Document logout propagation delay.
- Rate-limit sensitive endpoints, bound request/upload sizes and configure CORS origins by environment. Rate limiting does not replace authorization; choose shared state if limits must hold across replicas.
- Preserve safe upstream errors/status/correlation without logging Authorization or full sensitive request bodies. Metrics distinguish rejection, identity outage and upstream timeout.

## Verification

Use reactive HTTP tests with real filter wiring and stub upstreams: missing/empty/malformed/tampered token, Identity outage/timeout, method-aware public allowlist, exact path rewrite, preserved query/auth headers, spoofed identity headers, upstream 4xx/5xx and size limits. Test notification email route is not unintentionally anonymous. Security tests through Gateway do not substitute for direct-service negative tests.
