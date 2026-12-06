# Định hướng kiến trúc và roadmap ecommerce

- **Ngày đánh giá:** 2026-12-04.
- **Đối tượng:** người phát triển và bảo trì project.
- **Mục tiêu:** xây dựng một ecommerce base cho single-store production nhỏ, có thể tái sử dụng module và mở rộng về sau.
- **Phạm vi đã chốt:** một cửa hàng; ưu tiên production nhỏ trong giai đoạn 6–12 tháng; hỗ trợ nhiều payment provider.
- **Trạng thái:** đề xuất kiến trúc và backlog, không phải mô tả các chức năng đã hoàn tất.

## 1. Kết luận điều hành

Project có hướng phân chia domain hợp lý và các thành phần nền tảng đáng giữ: ports/adapters, stock locking, idempotency, payment reconciliation, outbox và inbox. Tuy nhiên, trạng thái hiện tại phù hợp với mô tả **hệ thống đang tách từ monolith sang các service**, chưa phải một nền tảng microservices đã tích hợp và được kiểm chứng production.

**Khuyến nghị chính: không tách thêm service ngay.** Ưu tiên hoàn thiện một hành trình mua hàng tin cậy:

> Checkout/Order → Inventory reservation → Payment → Fulfillment → Notification.

Khả năng tái sử dụng đến từ ownership dữ liệu, invariant, contract và kiểm thử rõ ràng; không đến từ việc mỗi danh từ nghiệp vụ trở thành một process độc lập.

### Giới hạn đánh giá

- Đánh giá dựa trên đọc source, cấu hình và tài liệu trong repository; không chạy build, test, hạ tầng hay provider thật trong đợt đánh giá này.
- Không kết luận hệ thống đã đạt database-per-service, distributed transaction, Saga hoặc exactly-once delivery.
- Các phát hiện bảo mật chi tiết tham chiếu từ [architecture-review.md](architecture-review.md); cần xác minh lại hiện trạng khi bắt đầu sửa.
- `src/` và root `pom.xml` là scaffold monolith cũ, không phải build/deployment entry point của active services, theo [README](../README.md#L7-L12).
- Tài liệu Shopify/Medusa là nguồn tham khảo về phân chia nghiệp vụ; các lựa chọn triển khai dưới đây là khuyến nghị riêng cho quy mô project, không phải kiến trúc nội bộ được các nền tảng đó công bố.

## 2. Hiện trạng và khoảng trống chính

| Khía cạnh | Hiện trạng | Khoảng trống cần xử lý |
|---|---|---|
| Service | Đã có Gateway, Identity, Customer, Catalog, Inventory, Cart, Order, Payment, Fulfillment, Notification, File và Chat | Số process lớn hơn mức hoàn thiện tích hợp/vận hành hiện tại |
| Purchase flow | Có các thành phần catalog, cart, order lifecycle, payment và stock | Chưa có bằng chứng toàn bộ flow chạy end-to-end giữa active services |
| Checkout | Scaffold cũ có checkout, idempotency và reservation | Chưa có process manager liên-service đủ khả năng phục hồi partial failure |
| Messaging | Identity → Kafka → Notification có implementation | Order/Payment còn dấu vết handler và dependency in-process từ monolith |
| Data | PostgreSQL cho commerce; MongoDB cho File/Chat | Provision DB, datasource, migration và quyền sở hữu datastore chưa đồng bộ |
| Deployment | Compose phục vụ dependency local; Gateway trỏ localhost | Chưa có topology triển khai đầy đủ cho các application |
| Security | Có JWT, role/permission và Gateway | Cần khắc phục các P0 trong review hiện có trước khi public |
| Operations | Có một số worker và test | Chưa chứng minh khả năng recovery, monitoring, backup/restore và E2E checkout |

Các điểm vào code/tài liệu quan trọng:

- [README: phạm vi và mức độ hoàn thiện](../README.md#L99-L106).
- [Order placement hiện tại](../order/src/main/java/com/abug/order/application/usecase/PlaceOrderService.java).
- [Inventory reservation service](../inventory/src/main/java/com/abug/inventory/application/InventoryService.java).
- [Payment creation](../payment/src/main/java/com/abug/payment/application/usecase/CreatePaymentService.java).
- [Identity outbox publisher](../identity/src/main/java/com/abug/identity/infrastructure/external/messaging/OutboxPublisher.java).
- [Compose dependency local](../compose.yml).
- [Gateway routing](../api-gateway/src/main/resources/application.yaml).

## 3. Ranh giới module và quyết định tách service

**Module** là ranh giới nghiệp vụ và ownership. **Service** là đơn vị triển khai. Một service có thể chứa nhiều module được tổ chức độc lập mà không cần thêm network hop.

| Boundary | Sở hữu | Quyết định giai đoạn đầu |
|---|---|---|
| Identity | Credentials, authentication, token, role/permission | Giữ riêng; không sở hữu business commerce |
| Customer / Customer | Contact, address book, preferences, privacy | Mở rộng Customer theo nhu cầu checkout; chưa cần đổi tên hoặc tạo Customer service mới |
| Catalog | Product, publication state, SKU/variant, category, media reference, giá niêm yết hiện tại | Tách thành service Catalog |
| Inventory | Stock, availability, reservation và stock mutation history | Tách thành service Inventory |
| Cart | Lựa chọn mua có thể thay đổi của khách | Giữ service hiện có; không quyết định giá hoặc tồn kho cuối cùng |
| Checkout | Validation, quote acceptance, purchase orchestration, recovery | Đặt application module/process manager trong Order; không tạo service mới |
| Order | Commercial snapshot, order lifecycle, history | Giữ riêng; là nguồn sự thật về đơn hàng |
| Pricing | Tính quote, discount/tax/shipping allocation | Module nội bộ trong Checkout/Order trước; không tạo Pricing service |
| Payment | Provider attempts, callbacks, reconciliation, capture/refund | Giữ riêng; provider-neutral contract với adapter cụ thể |
| Fulfillment / Fulfillment | Fulfillment quantities, fulfillment, tracking, address snapshot | Giữ service hiện có nhưng tích hợp với Order; chưa mở rộng carrier workflow phức tạp |
| Notification | Templates, delivery attempts, delivery status | Asynchronous downstream; không quyết định thành công của giao dịch mua |
| File | Metadata, object lifecycle và quyền truy cập media | Giữ technical boundary; dùng object storage trước scale-out |
| Chat | Conversations, messages và realtime delivery | Ngoài critical path; hoãn mở rộng cho tới khi commerce core ổn định |
| Gateway | Routing, edge security, request correlation, rate limiting | Không chứa orchestration nghiệp vụ; không thay thế service-side authorization |

### Khi nào mới nên tách thêm?

- **Inventory khỏi Product:** có multi-warehouse, WMS/ERP, contention cao hoặc đội vận hành tồn kho độc lập.
- **Pricing/Promotion:** có price lists, customer groups, campaigns hoặc release cadence khác core checkout.
- **Checkout khỏi Order:** nhiều loại checkout/kênh bán và nhu cầu scale/ownership riêng đã được chứng minh.
- **Fulfillment sâu hơn Fulfillment:** có split fulfillment, nhiều carrier, warehouse routing hoặc integration độc lập.

Không extract chỉ vì dự đoán rằng hệ thống có thể lớn lên.

## 4. Module còn thiếu hoặc cần hoàn thiện

### 4.1. Cần cho base production nhỏ

| Module/capability | Phạm vi tối thiểu |
|---|---|
| Checkout orchestration | Buyer-scoped idempotency, server-side reprice/revalidate, durable workflow state và recovery |
| Inventory reservation | Reservation ID, order/checkout reference, line quantities, TTL, idempotent reserve/consume/release, reconciliation |
| Customer address | Địa chỉ có cấu trúc, contact, lựa chọn địa chỉ; Order lưu snapshot thay vì tham chiếu dữ liệu mutable |
| Catalog | Publication state, SKU/variant khi mặt hàng yêu cầu, category và media association |
| Pricing | Một nơi tính final quote; currency, rounding, shipping và tax policy rõ; lưu allocations vào order |
| Payment provider abstraction | Provider registry, capability contract, signature verification, status mapping và reconciliation |
| Fulfillment lifecycle | Tạo fulfillment từ order hợp lệ, kiểm soát quantity/state và operator authorization |
| Integration reliability | Outbox/inbox, versioned contracts, retry, DLQ/replay, correlation IDs |
| Production platform | Migration, secrets, private networking, health, metrics/traces/logs, backups, CI và E2E tests |

Với catalog rất đơn giản, một product có thể chỉ có một SKU. Không cần ép mọi cửa hàng dùng option/variant phức tạp ngay từ đầu.

### 4.2. Hoãn tới khi có nhu cầu thực tế

- Marketplace: seller onboarding, catalog ownership, commission, payout và split order. Trường `sellerId` không đồng nghĩa đã có marketplace model.
- Multi-warehouse, multi-currency, regional tax/duties và price lists.
- Promotion engine đầy đủ: eligibility, stacking, campaign budget và usage limits.
- Returns/RMA, exchanges và partial refunds phức tạp.
- Search engine chuyên dụng, recommendations, analytics warehouse và customer support automation.

## 5. Luồng nghiệp vụ đề xuất

### 5.1. Đặt hàng và thanh toán

1. Client gửi items hoặc cart reference/version, địa chỉ, shipping/payment selection và `Idempotency-Key` tới Checkout trong Order.
2. Checkout xác thực buyer, kiểm tra request, tổng hợp SKU trùng và tính lại quote từ dữ liệu server. Không tin unit price/tổng tiền do client hoặc Cart cung cấp.
3. Order tạo durable checkout workflow với stable checkout/order ID trước khi gọi reserve. Catalog cung cấp sellability/giá; Inventory nhận reservation ID và xử lý reserve idempotently.
4. Inventory kiểm tra availability, lock theo thứ tự ổn định và trả reservation result. Quote được chốt theo policy rõ ràng; nếu giá thay đổi ngoài mức được chấp nhận, client phải xác nhận lại.
5. Order lưu `PENDING_PAYMENT` cùng commercial snapshot và outbox event. Nếu reserve thành công nhưng lưu order thất bại, workflow recovery hoặc reservation TTL phải giải phóng phần giữ hàng.
6. Payment nhận yêu cầu tạo attempt cho order/provider được phép. Payment kiểm tra payable order qua contract rõ ràng, bind attempt với buyer, order, amount, currency và expiry.
7. Callback/webhook đã xác minh hoặc reconciliation worker cập nhật Payment trong local transaction và ghi outbox event. Browser redirect không phải bằng chứng thanh toán thành công.
8. Order consume payment event idempotently, ghi tiến trình settlement và yêu cầu Inventory consume reservation. Chỉ phát `FulfillmentRequested` sau khi payment và inventory settlement đều hợp lệ.
9. Fulfillment xử lý command idempotently; Notification consume business facts độc lập. Lỗi email không đảo ngược order/payment.

### 5.2. Các tình huống lỗi phải có policy

| Tình huống | Hành vi bắt buộc |
|---|---|
| Reserve timeout, chưa biết kết quả | Query/retry bằng cùng reservation ID; không tạo reservation mới một cách mù quáng |
| Order persist thất bại sau reserve | Release bằng recovery job hoặc TTL; có audit và cảnh báo khi quá hạn |
| Một payment attempt thất bại | Không mặc định hủy order; cho retry attempt nếu order còn payable và reservation còn hợp lệ |
| Order hết hạn hoặc bị hủy | Chuyển state có điều kiện; release reservation idempotently |
| Payment thành công sau order expiry | Chuyển review/recovery hoặc refund theo policy; không tự ship khi stock đã được release |
| Payment thành công nhưng consume stock chưa xong | Giữ settlement pending, retry/reconcile; chưa cho fulfillment |
| Callback/event bị gửi trùng hoặc sai thứ tự | Dedup + guarded state transition; không tiêu thụ stock hoặc tạo fulfillment trùng |
| Refund thành công | Cập nhật financial state; chỉ restock theo return/cancellation policy, không coi mọi refund là hàng đã quay về kho |
| Cart thay đổi trong lúc checkout | Chỉ loại bỏ items/quantities đã checkout dựa trên version; không xóa toàn bộ giỏ mới của khách |

### 5.3. Trạng thái và snapshot

Theo dõi riêng các chiều trạng thái:

- **Order lifecycle:** pending, confirmed, cancelled, expired hoặc review.
- **Payment:** attempt pending/succeeded/failed; refund có lifecycle riêng.
- **Reservation:** held, consumed, released hoặc expired.
- **Fulfillment:** not fulfilled, partially fulfilled, fulfilled; fulfillment có tracking lifecycle riêng.

Tên enum cuối cùng cần đối chiếu code hiện có; đây là mô hình đích, không yêu cầu đổi enum hàng loạt.

Order lưu snapshot bất biến của SKU/title, quantities, unit price/currency, discount/tax/shipping allocations, total, contact/address và selected methods. Thay đổi Customer/Catalog về sau không được sửa lịch sử order. Refund và fulfillment có records/history riêng thay vì ghi đè snapshot ban đầu.

## 6. Contract và ownership dữ liệu

### 6.1. Giao tiếp đồng bộ

| Caller → owner | Contract | Lưu ý |
|---|---|---|
| Cart → Catalog | Catalog display snapshot | Chỉ phục vụ hiển thị; không authoritative cho checkout |
| Order → Inventory | Reserve/consume/release reservation | Stable ID, request hash, state guards, timeout và retry semantics |
| Payment → Order | Payable order projection/eligibility | HTTP response không tạo distributed lock; Order vẫn phải xử lý race với expiry/cancellation |
| Customer → File | Media upload/association | Có cleanup/reconciliation khi bytes và metadata không cùng thành công |

### 6.2. Integration events và commands

| Producer | Message đề xuất | Consumer | Ý nghĩa |
|---|---|---|---|
| Payment | `PaymentSucceeded`, `PaymentFailed`, `PaymentRefunded` | Order | Fact về attempt/financial result; không trực tiếp sửa order DB |
| Inventory | `ReservationExpired` | Order | Reconcile checkout/order khi reservation không còn hiệu lực |
| Order | `OrderConfirmed`, `OrderCancelled`, `OrderExpired` | Notification và downstream projections | Fact thương mại đã commit |
| Order | `FulfillmentRequested` | Fulfillment | Command có đích; chỉ phát khi đủ điều kiện fulfillment |
| Fulfillment | `FulfillmentCreated`, `FulfillmentShipped`, `FulfillmentDelivered` | Order projection, Notification | Cập nhật fulfillment/tracking, không sửa payment state |

Tên message/topic là đề xuất, cần version contract trước khi triển khai. Envelope tối thiểu gồm `eventId` hoặc `messageId`, type/version, aggregate ID, occurred-at, producer, correlation ID và causation ID. Payload chỉ chứa dữ liệu cần thiết; tránh phát PII không cần thiết lên nhiều consumer.

- Producer ghi business state + outbox trong cùng **local transaction**.
- Consumer ghi inbox/dedup + local mutation atomically. Remote side effects cần durable intent riêng; không thể làm chúng atomic chỉ bằng inbox transaction.
- Thiết kế theo **at-least-once delivery + idempotent processing**, không hứa exactly-once end-to-end.
- Chọn partition key phù hợp; không giả định thứ tự toàn cục hoặc thứ tự giữa các topic.
- Có retry/backoff, lease recovery, DLQ, replay, retention và monitoring.
- Mỗi service là owner duy nhất của tables/writes; không đọc/ghi trực tiếp DB của service khác. Có thể dùng chung PostgreSQL cluster ban đầu nhưng phải tách database/schema, credentials và migration ownership.

Root [OutboxDispatcher](../src/main/java/io/order/backend/common/infrastructure/messaging/OutboxDispatcher.java) có thể tham khảo retry/inbox concepts, nhưng là cơ chế in-process, không phải transport liên-service.

## 7. Đánh giá công nghệ

| Công nghệ | Đánh giá | Hành động |
|---|---|---|
| Java 21 + Spring Boot | Phù hợp transactional commerce và quy mô mục tiêu | Chuẩn hóa dependency/BOM, kiểm tra compatibility Spring Boot/Cloud |
| PostgreSQL | Phù hợp Order, Payment, Inventory | Flyway, constraints, locking/versioning, backup/restore |
| Kafka | Phù hợp durable events; có chi phí vận hành | Giữ vì đã có trong stack; hoàn thiện core event flow, không dùng thay mọi HTTP call |
| OpenFeign | Phù hợp bounded synchronous queries/commands | Timeouts, retry chỉ khi idempotent, service authentication và contract tests |
| WebFlux Gateway | Phù hợp edge routing | Không đưa business orchestration vào gateway; service vẫn tự authorize |
| JWT/JWKS | Phù hợp local token verification | Verify chữ ký, issuer/audience/expiry; chốt rotation/revocation policy |
| MongoDB | Hợp lý cho Chat documents; tùy chọn cho file metadata | Tách DB/credentials; không dùng cho commerce truth chỉ để đồng nhất stack |
| Local filesystem | Đủ cho development, hạn chế khi scale-out | Object storage S3-compatible, lifecycle cleanup và access policy |
| Ports/adapters | Tốt cho tái sử dụng và provider integration | Không tạo interface/pattern chỉ để tăng số lớp |
| Shared libraries | Hữu ích nếu phạm vi hẹp | Chỉ share platform conventions/contracts/test support; không share domain entities/repositories/use cases |

Chưa cần thêm Kubernetes, service mesh, event sourcing, CQRS platform hoặc workflow engine. Ưu tiên container deployment đơn giản, data ownership, observability và recovery trước.

## 8. Roadmap theo giai đoạn

### P0 — An toàn và chạy độc lập

- [ ] Xác minh/sửa P0 security trong [review hiện có](architecture-review.md#L38-L69): verified JWT decoder, owner/admin policy, email relay, token logging/CORS.
- [ ] Mỗi service trong launch scope build độc lập; loại bỏ unresolved root/common dependencies.
- [ ] Sửa datasource/config, provision DB riêng và tách Chat/File Mongo databases.
- [ ] Migration theo service; deployed environment dùng schema validation thay vì `ddl-auto=update/create`.
- [ ] Chuẩn hóa Maven/BOM và environment config; Dockerfiles + Compose chạy applications bằng service DNS/health checks.
- [ ] Sửa Notification wiring/native SQL và worker lease/retry/recovery trước khi dùng cho commerce.
- [ ] Không public `internal/**` hoặc cổng dependency; secrets lấy từ môi trường/secret store, không dùng default development credentials.

**Điều kiện hoàn tất:** launch-scope services build/start độc lập, migration chạy trên DB mới và security negative tests pass cả trực tiếp service lẫn qua Gateway.

### P1 — Commerce flow tin cậy và nhiều payment provider

- [ ] Checkout module/process manager trong Order với durable workflow state và idempotency.
- [ ] Reservation ledger trong Inventory; sửa mismatch Order client/Inventory internal API.
- [ ] Authoritative quote, structured address và immutable order snapshots.
- [ ] Order/Payment outbox + consumers/inbox thực sự qua Kafka.
- [ ] Provider-neutral Payment port; giữ VNPay adapter, thêm provider thứ hai khi shared capability contract đã ổn định.
- [ ] Callback verification, reconciliation, late-payment/review, cancellation và refund policy.
- [ ] Fulfillment nhận idempotent fulfillment command thay vì tự tạo từ arbitrary order input.
- [ ] Catalog/customer baseline đủ cho hàng hóa và checkout thực tế.

**Điều kiện hoàn tất:** happy path và failure/recovery paths được kiểm chứng E2E; không oversell, không double settlement và không fulfillment khi điều kiện chưa đủ.

### P2 — Production-small readiness

- [ ] Actuator health/readiness, metrics, distributed traces và redacted structured logs.
- [ ] Alerts cho outbox backlog, Kafka lag, stuck checkout/reservation và payment reconciliation failures.
- [ ] HTTP timeout/retry budget, private networking và service identity cho internal commands.
- [ ] Object storage, media visibility/content/size policy và orphan cleanup.
- [ ] CI per service + contract/E2E tests; migration rollout và rollback/recovery playbook.
- [ ] Backup/restore drill, secret rotation và incident runbooks.

**Điều kiện hoàn tất:** vận hành được production-like deployment, chứng minh recovery sau restart và restore dữ liệu. P0 + P1 + P2 là launch gates, không đưa observability/backup sang sau khi public.

### P3 — Mở rộng theo nhu cầu đã xác nhận

Promotions, returns/RMA, carrier integration, search/analytics và eventual service extraction. Chỉ triển khai khi có business case hoặc số liệu tải/ownership chứng minh nhu cầu.

## 9. Kiểm chứng và tiêu chí nghiệm thu

1. **Build/config:** từng service build/test độc lập; migration chạy trên DB sạch và nâng cấp từ version trước; Compose health checks đúng.
2. **Security:** forged/expired token bị từ chối; cross-user access và role escalation bị chặn; email relay không public; logs không chứa credential.
3. **Concurrency:** PostgreSQL integration tests cho concurrent checkout, duplicate reserve/consume/release và expiry; không stock âm/oversell.
4. **Contracts:** test actual HTTP payload và Kafka serialization/version compatibility; không chỉ mock producer/consumer.
5. **Provider:** mỗi adapter có contract suite cho valid/invalid signatures, duplicate callbacks, amount/currency mismatch, query/reconcile và refund theo capability hỗ trợ.
6. **E2E:** success, insufficient stock, stale quote, failed attempt rồi retry, cancellation, expiry, late payment, duplicate/out-of-order event, refund và fulfillment.
7. **Failure injection:** crash sau reserve, sau provider success, sau publish ack/trước mark, sau inbox commit; workflow phải hồi phục mà không nhân đôi business effect.
8. **Operations:** trace correlation xuyên flow; alert khi worker stuck/backlog tăng; restore backup và kiểm tra reconciliation sau restore.

Không coi unit tests pass hoặc một happy path demo là bằng chứng production-ready.

## 10. Tham chiếu và cách áp dụng

### Shopify

Tham khảo cách phân biệt Order, financial transaction, inventory và fulfillment thay vì gộp thành một trạng thái duy nhất. Không suy từ API resource của Shopify rằng mỗi resource bắt buộc là một microservice trong project này.

- [Orders and fulfillment](https://shopify.dev/docs/apps/build/orders-fulfillment)
- [Order management apps](https://shopify.dev/docs/apps/build/orders-fulfillment/order-management-apps)
- [Inventory management apps](https://shopify.dev/docs/apps/build/inventory-management-apps)

### Medusa

Tham khảo commerce modules và workflow coordination: Product, Cart, Order, Payment, Inventory, Fulfillment, Customer và Promotion. Áp dụng boundary/contract trước, deployment separation sau.

- [Commerce Modules](https://docs.medusajs.com/resources/commerce-modules)
- [Commerce modules and workflows](https://docs.medusajs.com/learn/fundamentals/modules/commerce-modules)
- [Inventory in commerce flows](https://docs.medusajs.com/resources/commerce-modules/inventory/inventory-in-flows)
- [Payment Module](https://docs.medusajs.com/resources/commerce-modules/payment)

### Tài liệu nội bộ

- [README: hiện trạng repository](../README.md)
- [Architecture review: phát hiện kỹ thuật và bảo mật](architecture-review.md)
- [OpenAPI scaffold cũ: tham khảo ý định nghiệp vụ, không phải active API contract](../src/main/resources/openapi.yml)
