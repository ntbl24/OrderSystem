---
name: testing-pyramid
description: >
  Use this skill whenever writing, fixing, or reviewing tests in a Spring Boot 4 / Java project:
  unit tests (JUnit 5, Mockito, AssertJ), slice tests (@WebMvcTest, @DataJpaTest, MockMvc),
  integration tests (@SpringBootTest, RestTestClient, Testcontainers), security tests
  (@WithMockUser, csrf()), and test naming. Use it even if the user only says "add tests",
  "write a test for X", or "why does this test fail". Not for frontend or browser e2e tests.
---

# Testing Pyramid

## OrderSystem evidence-first test selection

Read [service architecture](../service-architecture/SKILL.md). Build in the service folder, not root scaffold. Inspect its POM for Surefire/Failsafe inclusion: `*IT` may require `verify`, not `test`. Report commands, passed/failed counts and skipped dependency-dependent tests; never infer execution from `target/` artifacts.

Prioritize these regression scenarios from the service review:
- Identity: ordinary user cannot update another account or grant roles; simultaneous refresh has one winner; revocation covers refresh horizon. Mocked decoder tests do not prove real bearer verification.
- Chat/File/Notification: tampered, expired, wrong issuer/audience and malformed-claim JWTs rejected by the real security chain on direct service calls. Use real token decoding as well as `jwt()`/mock users for authorization tests.
- Notification: context starts with every use-case port wired; execute enqueue/claim/markSent/markFailed native SQL on PostgreSQL; duplicate event delivery; concurrent workers; restart after claim; timeout after provider acceptance. Assert defaults, timestamps and transition row counts.
- Chat: nonmember cannot read/send; empty/multiple participant handling matches supported conversation type; concurrent direct-conversation creation; paginated stable history; persisted message remains retrievable after socket failure.
- File: oversized/type-mismatched upload, explicit public/private download policy, filesystem success + metadata failure cleanup, bounded-memory download. Use temporary directories, not real user storage.
- Business services: remote success + local rollback, duplicate stock settlement/payment callback/refund, expiry races and unauthorized internal calls.

Do not freeze a vulnerability into a golden test simply because current code allows it. Separate characterization from desired policy and add a failing security regression before a future code fix. Only relax security for tests unrelated to authentication; security/contract acceptance tests must load real policy.

## Structure

Rough guideline, not a hard quota. Prefer the lowest tier that can prove the behavior.

```
Unit Tests         — fast, no Spring context, mock dependencies         (~70%)
Slice Tests        — partial Spring context (@WebMvcTest, @DataJpaTest) (~20%)
Integration Tests  — full context + real DB via Testcontainers          (~10%)
```

## Conventions (apply to every test)

- Name: `methodName_condition_expectedBehavior` (e.g. `createOrder_whenInventoryUnavailable_shouldThrowException`)
- Body: `// Given`, `// When`, `// Then` comments (use `// When / Then` for exception assertions)
- Assertions: AssertJ only (`assertThat`, `assertThatThrownBy`)
- Mocks: `@ExtendWith(MockitoExtension.class)` + `@Mock` / `@InjectMocks`
- Test data: use builders / object-mother helpers (e.g. `OrderFixtures.anOrder()`), do not repeat `Order.create(...)` with magic values everywhere
- Prefer `@ParameterizedTest` for validation cases and `@Nested` to group by scenario
- Verify only meaningful interactions. Do not `verify` every call; over-verifying makes tests brittle
- Do not mock types you do not own (e.g. `JdbcTemplate`, `RestClient`). Test against a real instance or a Testcontainer

## Dependencies and imports (Boot 4)

Boot 4 is modular: test slices live in their own starters and packages. Verify against the
Boot version in the project's `pom.xml` before writing imports; do not guess from Boot 3 habits.

```xml
<!-- Test starters: add only the ones the module needs -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-webmvc-test</artifactId>
    <scope>test</scope>
</dependency>
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-data-jpa-test</artifactId>
    <scope>test</scope>
</dependency>
<dependency>
    <groupId>org.springframework.security</groupId>
    <artifactId>spring-security-test</artifactId>
    <scope>test</scope>
</dependency>

<!-- Testcontainers -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-testcontainers</artifactId>
    <scope>test</scope>
</dependency>
<dependency>
    <groupId>org.testcontainers</groupId>
    <artifactId>postgresql</artifactId>
    <scope>test</scope>
</dependency>
```

Typical Boot 4 imports (package names moved with the modularization; if the IDE or compiler
disagrees, trust the compiler and the project's existing tests):

```java
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
```

## Unit Tests — Services

```java
@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock private OrderRepository orderRepository;
    @Mock private InventoryService inventoryService;

    @InjectMocks private OrderService orderService;

    @Test
    void createOrder_whenItemsAvailable_shouldSaveAndReturnOrder() {
        // Given
        var request = new CreateOrderRequest(
            "user@example.com", List.of(new OrderItemRequest(UUID.randomUUID(), 2)));
        var savedOrder = Order.create("user@example.com");
        when(orderRepository.save(any(Order.class))).thenReturn(savedOrder);
        // void methods on mocks already do nothing: no doNothing() needed

        // When
        Order result = orderService.createOrder(request);

        // Then
        assertThat(result.getCustomerEmail()).isEqualTo("user@example.com");
        verify(inventoryService).reserve(request.items());
        verify(orderRepository).save(any(Order.class));
    }

    @Test
    void createOrder_whenInventoryUnavailable_shouldThrowException() {
        // Given
        var request = new CreateOrderRequest(
            "user@example.com", List.of(new OrderItemRequest(UUID.randomUUID(), 2)));
        doThrow(new InsufficientInventoryException("Out of stock"))
            .when(inventoryService).reserve(any());

        // When / Then
        assertThatThrownBy(() -> orderService.createOrder(request))
            .isInstanceOf(InsufficientInventoryException.class)
            .hasMessage("Out of stock");
        verifyNoInteractions(orderRepository);
    }
}
```

## Slice Tests — Controllers (@WebMvcTest)

Spring Security is active in `@WebMvcTest`. Two things are required or every request fails:

1. `@WithMockUser` (otherwise 401/403)
2. `.with(csrf())` on POST / PUT / PATCH / DELETE, unless the app disables CSRF (stateless API).
   Without it you get 403 even with a mock user. Requires `spring-security-test`.

Always send a valid request body in happy-path tests (non-empty items, valid email).

```java
@WebMvcTest(OrderController.class)
class OrderControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @MockitoBean OrderService orderService;

    @Test
    @WithMockUser(roles = "USER")
    void createOrder_withValidRequest_shouldReturn201() throws Exception {
        // Given
        var request = new CreateOrderRequest(
            "user@example.com", List.of(new OrderItemRequest(UUID.randomUUID(), 2)));
        when(orderService.createOrder(any())).thenReturn(Order.create("user@example.com"));

        // When / Then
        mockMvc.perform(post("/api/v1/orders")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(jsonPath("$.data.customerEmail").value("user@example.com"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"customerEmail\":\"\"}", "{\"customerEmail\":\"not-an-email\"}"})
    @WithMockUser
    void createOrder_withInvalidRequest_shouldReturn400(String body) throws Exception {
        mockMvc.perform(post("/api/v1/orders")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.success").value(false))
            .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));
    }
}
```

### Security tests

Cover access rules explicitly, not just the happy path:

```java
@Test
void createOrder_withoutAuthentication_shouldReturn401() throws Exception {
    mockMvc.perform(post("/api/v1/orders")
            .with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content("{}"))
        .andExpect(status().isUnauthorized());
}

@Test
@WithMockUser(roles = "USER")
void deleteOrder_withUserRole_shouldReturn403() throws Exception {
    mockMvc.perform(delete("/api/v1/orders/{id}", UUID.randomUUID()).with(csrf()))
        .andExpect(status().isForbidden());
}
```

## Slice Tests — Repositories (@DataJpaTest)

```java
@DataJpaTest
@AutoConfigureTestDatabase(replace = Replace.NONE) // use real DB (Testcontainers), never H2
@Import(TestcontainersConfig.class)
class OrderRepositoryTest {

    @Autowired OrderRepository orderRepository;

    @Test
    void findByStatus_shouldReturnMatchingOrders() {
        // Given
        orderRepository.save(Order.create("a@example.com"));
        var shipped = orderRepository.save(Order.create("b@example.com"));
        shipped.ship();
        orderRepository.saveAndFlush(shipped);

        // When
        List<Order> pending = orderRepository
            .findByStatus(OrderStatus.PENDING, Pageable.unpaged()).getContent();

        // Then
        assertThat(pending).hasSize(1);
        assertThat(pending.get(0).getCustomerEmail()).isEqualTo("a@example.com");
    }
}
```

`@DataJpaTest` is `@Transactional` and rolls back after each test, so no manual cleanup is needed here.

## Integration Tests — Testcontainers

```java
// Shared config
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfig {

    @Bean
    @ServiceConnection
    PostgreSQLContainer<?> postgresContainer() {
        return new PostgreSQLContainer<>("postgres:16-alpine").withReuse(true);
    }
}
```

Container lifecycle: a `@Bean` container lives as long as its Spring context. `@DataJpaTest`
and `@SpringBootTest` build different contexts, so each starts its own container. To share one
container across all tests, either use a static singleton container held in a base class /
shared holder, or keep `withReuse(true)` and set `testcontainers.reuse.enable=true` in
`~/.testcontainers.properties` (local development only, not CI).

```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(TestcontainersConfig.class)
class OrderIntegrationTest {

    @Autowired RestTestClient restTestClient;
    @Autowired OrderRepository orderRepository;

    @AfterEach
    void cleanUp() {
        // @Transactional does NOT roll back with RANDOM_PORT: the server runs in another thread
        orderRepository.deleteAll();
    }

    @Test
    void createAndRetrieveOrder_endToEnd() {
        // Given
        var request = new CreateOrderRequest(
            "user@example.com", List.of(new OrderItemRequest(UUID.randomUUID(), 2)));

        // When: create
        restTestClient.post()
            .uri("/api/v1/orders")
            .body(request)
            .exchange()
            .expectStatus().isCreated();

        // Then: persisted
        assertThat(orderRepository.findAll())
            .singleElement()
            .satisfies(o -> assertThat(o.getCustomerEmail()).isEqualTo("user@example.com"));
    }
}
```

If the app requires authentication, the request above gets 401. Either add the project's
test credentials / token header to the request, or use a test profile that relaxes security.
Follow what existing integration tests in the project already do.

## Async code

Use Awaitility (`await().atMost(...).untilAsserted(...)`) instead of `Thread.sleep`.

## Gotchas
- Agent uses `@SpringBootTest` for everything — use slices for speed
- Agent uses `H2` in-memory DB for `@DataJpaTest` — use Testcontainers for accuracy
- Agent uses `@MockBean` — removed in Boot 4; use `@MockitoBean` (and `@MockitoSpyBean` for spies)
- Agent uses `TestRestTemplate` by habit — prefer `RestTestClient` with `@AutoConfigureRestTestClient` for Boot 4 HTTP integration tests
- Agent uses `Mockito.mock()` instead of `@Mock` — use annotations with `@ExtendWith(MockitoExtension.class)`
- Agent forgets `@WithMockUser` on controller tests — security filter blocks all requests
- Agent forgets `.with(csrf())` on POST/PUT/PATCH/DELETE in `@WebMvcTest` — gets 403 even when authenticated
- Agent copies Boot 3 imports and starters — check the Boot 4 module / package names above
- Agent leaves `// ...` placeholders or TODOs in generated tests — write the full flow
- Agent assumes `@Transactional` rolls back `RANDOM_PORT` tests — it does not; clean up explicitly
- Agent uses `assertEquals` from JUnit — use AssertJ (`assertThat(...).isEqualTo(...)`)
- Agent names tests `test_createOrder()` — use `createOrder_condition_expected()` pattern
- Agent adds `doNothing().when(mock).voidMethod()` — unnecessary for void methods on mocks