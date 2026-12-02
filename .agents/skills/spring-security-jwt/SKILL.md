---
name: spring-security-jwt
description: >
  Use when an application issues and validates its own first-party JWT access and refresh tokens,
  including existing Nimbus/Resource Server verification, password encoding, RBAC, method security,
  refresh rotation and trust boundaries. Preserve the current implementation stack.
---

# Spring Security — JWT

## OrderSystem precedence and threat boundaries

Read [service architecture](../service-architecture/SKILL.md). This repo already uses Nimbus/Spring OAuth2 Resource Server. **Do not add JJWT or a custom authentication filter just to copy the generic templates below.** Those are alternative single-service sketches, not compiled/tested artifacts of this repository. Preserve the existing `ApiResponse` error contract and actual JWT authority/subject mapping.

- Replace parse-only `CustomJwtDecoder` behavior with real verification: signature, explicit algorithm allowlist, trusted issuer/audience, required subject/jti/time claims and bounded clock skew. Constructing `Jwt` from `SignedJWT.parse` does not validate signature or expiration. Malformed claims must yield controlled 401s, not null-pointer 500s.
- Verify direct HTTP service calls as well as Gateway access. Socket.IO is a separate listener with its own authentication, origin, session-expiry/revocation and disconnect policy.
- Separate self updates/password changes from admin role/permission commands; enforce owner/admin policy before mutation in every entry point. Prevent authority mass assignment and test with a different user's ID.
- Never log bearer tokens, including handshake URL query tokens; prefer supported protected authentication transport and redact proxy/application logs. Protect handshake introspection failures by disconnecting, not accepting an anonymous session.
- Refresh rotation must atomically consume a token/family once; two simultaneous refreshes must not both succeed. Keep revocation until the maximum acceptance horizon (including the refresh window), not only access-token `exp`.
- Existing first-party refresh semantics need an explicit compatibility migration before introducing separate token types. Do not silently break clients while fixing validation.
- Account deletion/disable and role changes need a documented current-state/revocation policy. Expiry/signature alone does not ensure current authorization.
- Internal APIs and arbitrary email sending require authenticated capability-specific callers; a URL named `internal` is not protection. Deny by default and minimize public route matchers by method/path.
- Select BCrypt cost by measured deployment latency/throughput and policy, not a universal magic number. Configure stateless behavior for bearer APIs; disable CSRF only when credentials are not automatically attached by browsers.

The external-provider/extra-skill references in generic descriptions below are not installed skills here. Inspect the actual issuer contract and Spring Resource Server facilities rather than assuming those skills exist.

Spring Boot 4.x ships **Spring Security 7**: the lambda DSL is the *only* style — `and()`,
`authorizeRequests()`, `antMatchers()`, and `WebSecurityConfigurerAdapter` no longer exist, and
`AntPathRequestMatcher`/`MvcRequestMatcher` are replaced by `PathPatternRequestMatcher`
(`requestMatchers("/path/**")` uses it under the hood).

## Dependencies

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-security</artifactId>
</dependency>
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-api</artifactId>
    <version>0.12.6</version>
</dependency>
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-impl</artifactId>
    <version>0.12.6</version>
    <scope>runtime</scope>
</dependency>
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-jackson</artifactId>
    <version>0.12.6</version>
    <scope>runtime</scope>
</dependency>
```

## Security configuration

The illustrative [SecurityConfig](templates/SecurityConfig.java) is for an alternative custom-filter design, not the default for this repo.
It uses the lambda DSL, stateless bearer authentication, role rules, JSON 401/403 handlers and
disabled servlet registration for the security-chain filter. Bean method injection avoids
constructor cycles between the configuration and its own AuthenticationProvider bean.
Adapt the routes and roles to the project. CSRF disabling applies to header-only bearer APIs;
keep CSRF protection when browsers send authentication cookies automatically.

## JWT implementation

The illustrative [JwtService](templates/JwtService.java) and
[JwtAuthenticationFilter](templates/JwtAuthenticationFilter.java) templates form a separate custom-filter example; do not copy them over the existing Resource Server design.
The configuration keys are `app.jwt.secret`, `app.jwt.access-token-expiration`, and
`app.jwt.refresh-token-expiration` (durations in milliseconds).

The filter rejects expired, malformed, tampered, missing-expiration and refresh tokens with
401 and a Bearer challenge. It checks the current user's enabled, locked, account-expired and
credentials-expired flags before authentication. Deleted users also receive 401.
Database outages and downstream application failures must remain server failures, not be
masked as invalid credentials. Invalid supplied tokens are rejected even on public endpoints.

The filter's example error body uses Problem Details. For an existing legacy API, adapt this
response and the entry point below to the established error contract. Never log bearer tokens.
Register a filter bean only in the security chain: disable servlet-container registration
with a `FilterRegistrationBean<JwtAuthenticationFilter>` whose `enabled` flag is false.

These templates illustrate a single-service first-party token contract. Before sharing signing
keys or accepting tokens across services, define and validate issuer and audience, key rotation,
and revocation. Spring Security's resource-server support can also validate custom JWTs; preserve
it when it already fits the application. Token generation is not a complete refresh flow:
retain the rotation/reuse-detection requirements below.

## JSON 401/403

The configuration and filter templates use Problem Details for authentication and authorization
errors. Adapt both together for a legacy error contract. Missing credentials on a protected route
return 401; an authenticated caller without the required role returns 403. An invalid supplied
token returns 401 even when the route permits anonymous access.
Controller advice cannot handle exceptions thrown before the dispatcher servlet.

## Auth Controller

```java
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public ApiResponse<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok(authService.login(request));
    }

    @PostMapping("/refresh")
    public ApiResponse<AuthResponse> refresh(@Valid @RequestBody RefreshRequest request) {
        return ApiResponse.ok(authService.refresh(request.refreshToken()));
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AuthResponse>> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(201).body(ApiResponse.ok(authService.register(request)));
    }
}

public record AuthResponse(String accessToken, String refreshToken, long expiresIn) {}
```

## Method-Level Security

```java
// On service methods
@PreAuthorize("hasRole('ADMIN')")
public void deleteUser(UUID userId) { ... }

@PreAuthorize("hasRole('ADMIN') or #userId == authentication.principal.id")
public UserProfile getProfile(UUID userId) { ... }

@PostAuthorize("returnObject.email == authentication.name")
public User findById(UUID id) { ... }
```

## application.yml

```yaml
app:
  jwt:
    secret: ${JWT_SECRET} # min 256-bit base64 encoded key
    access-token-expiration: 900000   # 15 minutes
    refresh-token-expiration: 604800000 # 7 days
```

The example creates refresh tokens but does not implement a refresh endpoint. A production refresh
flow must accept only `type=refresh`, rotate the refresh token on every use, and revoke the previous
token (for example, with a hashed token-family record in a database or Redis).

## Gotchas
- Agent catches AuthenticationException broadly around user lookup - preserve AuthenticationServiceException as a server failure.
- Agent logs in disabled or locked users from valid JWTs - validate current account status as well as claims.
- Agent uses non-lambda chaining (`http.csrf().disable()`, `.and()`, `authorizeRequests()`) — removed in Security 7, won't compile; lambda DSL only: `csrf(AbstractHttpConfigurer::disable)`, `authorizeHttpRequests(...)`
- Agent writes `antMatchers()`/`mvcMatchers()` or `AntPathRequestMatcher`/`MvcRequestMatcher` — removed in Security 7; use `requestMatchers("/path/**")` (backed by `PathPatternRequestMatcher`) or `PathPatternRequestMatcher.withDefaults().matcher("/path/**")`
- Agent extends `WebSecurityConfigurerAdapter` — long gone; declare a `SecurityFilterChain` bean
- Agent calls `provider.setUserDetailsService(...)` — gone in Security 7; pass it to the constructor: `new DaoAuthenticationProvider(userDetailsService)`
- Agent lets `ExpiredJwtException` escape the filter — expired token becomes a 500 instead of 401; catch in filter
- Agent skips `exceptionHandling()` — clients get empty 401/403 bodies (or a login-page redirect); `@RestControllerAdvice` can't catch filter-level exceptions
- Agent stores JWT secret in code — always `${JWT_SECRET}` from environment (HS256 needs a ≥256-bit key or `Keys.hmacShaKeyFor` throws `WeakKeyException`)
- Agent uses `SessionCreationPolicy.IF_REQUIRED` — must be `STATELESS` for JWT
- Agent validates only signature and expiry — the bearer filter must accept `type=access` tokens only; refresh tokens belong to a separate refresh endpoint
- Agent forgets `@EnableMethodSecurity` for `@PreAuthorize` to work
- Agent chooses BCrypt cost without measurement — benchmark latency/throughput against deployment policy; do not lower cost just to make tests faster.
- Agent puts token validation logic in controller — belongs in filter
- Agent puts refresh tokens in localStorage examples — recommend httpOnly cookies or secure storage; refresh tokens are long-lived credentials
- Agent tests security with `@MockBean`/`@SpyBean` — removed in Boot 4; use `@MockitoBean`/`@MockitoSpyBean`, and add `@AutoConfigureMockMvc` — `@SpringBootTest` no longer provides `MockMvc` on its own
