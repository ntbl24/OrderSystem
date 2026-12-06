# Đánh giá kiến trúc service mẫu và định hướng skill

Ngày: 2026-12-01. Phạm vi chính: Identity, Chat, Notification, File; đọc thêm các use case/routing của Product, Cart, Order, Payment, Fulfillment, Customer, Gateway để tạo skill đúng repo.

## 1. Kết luận

Code có nền tảng tốt để tiếp tục thực hành microservices: use case/port/adapter rõ ở nhiều luồng, tách persistence model, dùng current-user port, có outbox và ý tưởng inbox/claim worker. Tuy nhiên, **chưa nên coi bốn service là template an toàn/hoàn thiện để nhân bản**. Những điểm thiếu quan trọng nằm ở trust boundary, authorization, khả năng chạy của Notification và phục hồi side effect — không phải thiếu thêm pattern hoặc interface.

Khuyến nghị: giữ cách tổ chức hiện tại, sửa các lỗi nền tảng trước; không đồng loạt thay bằng framework/shared library/Saga engine mới. Root `src/` là scaffold cũ theo README, không dùng làm chuẩn nghiệp vụ/build cho các service đang hoạt động.

### Giới hạn chứng cứ

- Đây là static review và đối chiếu caller/config/test source, không phải pentest hay chứng nhận production-ready.
- Không chạy Maven, Spring context, PostgreSQL, Mongo, Kafka hay gọi provider thật trong lượt này. Không kết luận test hiện tại pass/fail.
- Reviewer song song không chạy được do permission mode; phần đánh giá được thực hiện trực tiếp. Lệnh kiểm tra tự động frontmatter/local links và `git diff --check` cuối lượt cũng bị permission mode chặn, nên không có kết quả xác nhận tự động cho các kiểm tra này.
- Phân biệt lỗi xác định từ source với rủi ro phụ thuộc deployment/contract; không suy diễn có database-per-service, Saga hoặc exactly-once.
- Chỉ chỉnh tài liệu/skill; các lỗi code bên dưới **chưa được sửa**.

## 2. Ưu điểm nên giữ

| Khía cạnh | Điểm tốt | Giới hạn cần hiểu |
|---|---|---|
| Phân lớp/ports | Identity, File, Chat dùng inbound/outbound ports, use case và persistence adapter | Vẫn có transport/framework/concrete dependency lọt vào application |
| Actor boundary | `CurrentUserPort` giúp use case không đọc SecurityContext trực tiếp | Lấy được actor chưa đồng nghĩa đã authorize actor với resource |
| Identity | BCrypt, role/permission, user + outbox intent trong application transaction | Decoder resource-server chưa verify; update user chưa có policy đúng |
| Messaging | Outbox đợi broker ack mới mark published | Có duplicate window; chưa có claim/recovery đầy đủ cho nhiều publisher |
| Notification | Inbox key theo event, `SKIP LOCKED`, claim riêng và gọi provider ngoài claim transaction | Wiring/SQL lỗi; chưa lease/retry/recovery |
| Chat | Kiểm tra participant ở cả tạo message và đọc history | Tạo conversation chưa xử lý đúng cardinality/type; history không giới hạn |
| File | File ID do server sinh, metadata có owner, storage port riêng | Chưa có phân loại visibility/kiểm soát nội dung và xử lý orphan |
| Kiểm thử | Identity có unit, web slice, persistence/integration test source | Ba service còn lại chỉ thấy context test; mock không chứng minh SQL/JWT thật |

Bằng chứng tiêu biểu: [UserService:34-62](../identity/src/main/java/com/abug/identity/application/usecase/UserService.java#L34-L62), [OutboxEventPublisher:23-35](../identity/src/main/java/com/abug/identity/infrastructure/external/messaging/OutboxEventPublisher.java#L23-L35), [NotificationClaimService:19-31](../notification/src/main/java/com/abug/notification/application/usecase/NotificationClaimService.java#L19-L31), [CreateChatMessageService:36-49](../chat-service/src/main/java/com/abug/chat_service/application/usecase/CreateChatMessageService.java#L36-L49), [ChatMessageQueryService:28-35](../chat-service/src/main/java/com/abug/chat_service/application/usecase/ChatMessageQueryService.java#L28-L35).

## 3. Phát hiện ưu tiên

P0: ranh giới bảo mật cần sửa trước khi mở môi trường có người dùng khác. P1: chặn luồng chính hoặc có khả năng mất/nhân đôi hiệu ứng. P2: giới hạn thiết kế/cần quyết định nghiệp vụ.

### P0 — JWT decoder chỉ parse, không verify ở cả bốn service

- [Identity CustomJwtDecoder:15-24](../identity/src/main/java/com/abug/identity/infrastructure/configuration/CustomJwtDecoder.java#L15-L24)
- [Chat CustomJwtDecoder:16-25](../chat-service/src/main/java/com/abug/chat_service/infrastructure/configuration/CustomJwtDecoder.java#L16-L25)
- [Notification CustomJwtDecoder:16-25](../notification/src/main/java/com/abug/notification/common/configuration/CustomJwtDecoder.java#L16-L25)
- [File CustomJwtDecoder:16-25](../file-service/src/main/java/com/abug/file_service/common/configuration/CustomJwtDecoder.java#L16-L25)

`SignedJWT.parse()` rồi tạo `Jwt` không kiểm chữ ký, algorithm allowlist, issuer/audience, hạn sử dụng hay revocation. Resource-server chain dùng chính decoder này. Request đi thẳng cổng service với token có cấu trúc/claims phù hợp có thể được nhận thành principal/authorities mà không được xác minh. `JwtService.verifyToken()` của Identity không tự động được gọi bởi decoder này.

**Hướng sửa:** dùng verified Nimbus/Spring Resource Server decoder với validator rõ ràng; xác định revocation policy; test token sai chữ ký/hết hạn/claims lỗi qua security chain thật và trực tiếp từng service. Gateway không thay thế việc này.

### P0 — User thường có thể sửa userId khác và gán role

[UserController:51-54](../identity/src/main/java/com/abug/identity/infrastructure/web/controller/UserController.java#L51-L54) không có owner/admin guard. [UserService:77-90](../identity/src/main/java/com/abug/identity/application/usecase/UserService.java#L77-L90) tải theo userId và nhận danh sách role từ command rồi ghi password/roles, không kiểm actor.

Một tài khoản USER đã xác thực có thể yêu cầu sửa tài khoản khác hoặc gán role tồn tại cho chính mình. Đây là lỗi ngay cả khi đã sửa JWT decoder. Test [UserControllerTest:190-203](../identity/src/test/java/com/abug/identity/slice/web/UserControllerTest.java#L190-L203) đang khẳng định USER được gọi update, nhưng không chứng minh owner/role policy.

**Hướng sửa:** tách self-service password/customer command và admin role command; authorize trước mutation; `@Valid` và command invariants; negative tests cross-user và role escalation.

### P0 — Arbitrary email send được mở anonymous

[Notification SecurityConfig:24-38](../notification/src/main/java/com/abug/notification/common/configuration/SecurityConfig.java#L24-L38), [EmailController:18-20](../notification/src/main/java/com/abug/notification/infrastructure/web/controller/EmailController.java#L18-L20); Gateway cũng whitelist tại [AuthenticationFilter:34-38](../api-gateway/src/main/java/com/abug/gateway/common/configuration/AuthenticationFilter.java#L34-L38).

Caller không xác thực có thể yêu cầu hệ thống gửi email đến địa chỉ/nội dung do caller cung cấp bằng tài khoản provider của hệ thống. Rủi ro spam, quota/chi phí và uy tín gửi thư.

**Hướng sửa:** internal capability hoặc admin permission, validation/rate/quota, bảo vệ cả Gateway lẫn service; ưu tiên event business được kiểm soát thay cho public email relay.

### P0 — Socket.IO ghi bearer token vào log

[SocketHandler:28-34](../chat-service/src/main/java/com/abug/chat_service/infrastructure/web/websocket/SocketHandler.java#L28-L34) lấy token qua query và log nguyên token khi connect thành công. Người có quyền đọc log có thể sử dụng credential còn hiệu lực. Query token còn cần được redaction ở proxy/access log.

**Hướng sửa:** bỏ token khỏi log, chọn transport xác thực được thư viện hỗ trợ, kiểm soát log retention/access, expiry/revocation và fail-closed khi introspection lỗi. [SocketIOConfig:11-13](../chat-service/src/main/java/com/abug/chat_service/infrastructure/configuration/SocketIOConfig.java#L11-L13) đang chấp nhận origin `*`; cần allowlist theo môi trường, không coi origin là thay thế authentication.

### P1 — Notification thiếu implementation cho port worker cần inject

[NotificationWorker:23-25](../notification/src/main/java/com/abug/notification/infrastructure/worker/NotificationWorker.java#L23-L25) yêu cầu `NotificationResultUseCase`. [NotificationResultService:9-11](../notification/src/main/java/com/abug/notification/application/usecase/NotificationResultService.java#L9-L11) chỉ là class `@Service`, không implements interface; không tìm thấy implementation khác trong source.

Với wiring component scan hiện tại, Spring không có bean theo type port để tạo worker. Đây là lỗi wiring dự kiến chặn startup, không phải lỗi compiler Java; chưa chạy context để lấy stack trace.

**Hướng sửa:** implement đúng port và thêm context/wiring test không mock mất implementation cần kiểm tra.

### P1 — Hai native SQL của Notification không hợp lệ

[ProcessedEventJpaRepository:15-17](../notification/src/main/java/com/abug/notification/infrastructure/persistence/ProcessedEventJpaRepository.java#L15-L17) có dấu `)` thừa sau VALUES; [cùng file:49-52](../notification/src/main/java/com/abug/notification/infrastructure/persistence/ProcessedEventJpaRepository.java#L49-L52) thiếu dấu phẩy giữa hai assignment trong UPDATE.

Sau khi sửa startup, enqueue event và markFailed vẫn lỗi khi PostgreSQL thực thi. `created_at` cũng không được set bởi native INSERT; [ProcessedEventEntity:39-40](../notification/src/main/java/com/abug/notification/infrastructure/persistence/ProcessedEventEntity.java#L39-L40) chỉ dùng `@CreationTimestamp`, không chứng minh có database default. Kiểm tra schema/default trước khi kết luận timestamp được điền.

**Hướng sửa:** sửa SQL, migration/schema defaults và chạy tất cả native query trên PostgreSQL thật. Mockito không phát hiện được lỗi này.

### P1 — Claim xong rồi crash sẽ mắc kẹt PROCESSING

[NotificationClaimService:19-31](../notification/src/main/java/com/abug/notification/application/usecase/NotificationClaimService.java#L19-L31) đổi sang PROCESSING, trong khi [claimPending:24-31](../notification/src/main/java/com/abug/notification/infrastructure/persistence/ProcessedEventJpaRepository.java#L24-L31) chỉ lấy PENDING. Không thấy lease/timeout recovery cho PROCESSING hay lịch retry FAILED.

Khi process chết sau claim commit, các delivery đó không được lấy lại. Provider gửi thành công nhưng markSent thất bại còn tạo cửa sổ không biết đã gửi hay chưa.

**Hướng sửa:** lease/fencing token, attempt/nextAttemptAt, retry có giới hạn, terminal state/replay; conditional completion và reconcile/provider idempotency nếu có. Không hứa exactly-once email nếu provider không hỗ trợ.

### P1 — File bytes và Mongo metadata có partial-success window

[UploadFileService:35-44](../file-service/src/main/java/com/abug/file_service/application/usecase/UploadFileService.java#L35-L44) lưu bytes trước rồi lưu metadata, không cleanup khi metadata thất bại. Upload thành công ở disk + Mongo lỗi để lại file orphan; client retry tạo thêm file mới.

**Hướng sửa:** staged/finalized lifecycle hoặc cleanup có retry và orphan reconciliation; `@Transactional` đơn thuần không rollback filesystem. Local storage còn cần volume/backup/routing rõ khi có nhiều replica — đây là rủi ro deployment, không khẳng định đang chạy nhiều replica.

### P1 — Upload tin MIME client và download buffer toàn bộ file

[UploadFileService:37-40](../file-service/src/main/java/com/abug/file_service/application/usecase/UploadFileService.java#L37-L40) lưu content type client cung cấp; [LocalFileStorageAdapter:33-46](../file-service/src/main/java/com/abug/file_service/infrastructure/external/adapter/LocalFileStorageAdapter.java#L33-L46) chưa kiểm policy nội dung; [read:53-56](../file-service/src/main/java/com/abug/file_service/infrastructure/external/adapter/LocalFileStorageAdapter.java#L53-L56) dùng `readAllBytes`.

Chưa thấy application policy cho empty/type/signature/quota theo purpose; không kết luận framework không có multipart default limit. Với file lớn hoặc nhiều download đồng thời, buffer toàn bộ bytes tăng heap theo tổng dung lượng file đang đọc. Hai lần mở input stream cũng cần đóng rõ bằng try-with-resources.

**Hướng sửa:** allowlist theo purpose, kiểm nội dung thực tế, size/quota, path containment, stream/resource download, đóng stream, header an toàn. MD5 chỉ là checksum tiện dụng, không phải bằng chứng an toàn nội dung.

### P2 — File download public: cần quyết định nghiệp vụ thay vì mặc định

[File SecurityConfig:21-35](../file-service/src/main/java/com/abug/file_service/common/configuration/SecurityConfig.java#L21-L35) mở download; [DownloadFileService:23-28](../file-service/src/main/java/com/abug/file_service/application/usecase/DownloadFileService.java#L23-L28) không kiểm owner/visibility.

Public avatar có thể hợp lệ; private attachment thì không. Owner được lưu không tự bảo vệ download và UUID không phải authorization. Cần classification public/private/purpose, policy tải theo owner/membership hoặc signed capability có thời hạn. Không khẳng định hiện đã có private attachment nếu chưa có requirement.

### P2 — Conversation input nhiều participant nhưng chỉ xử lý phần tử đầu

[CreateConversationService:30-47](../chat-service/src/main/java/com/abug/chat_service/application/usecase/CreateConversationService.java#L30-L47) chỉ lấy `participantIds().getFirst()` và tạo hai customer, không xét đầy đủ participant theo type. Danh sách rỗng có thể gây lỗi nếu lọt vào use case; nhiều participant bị bỏ qua.

**Hướng sửa:** nếu chỉ hỗ trợ direct thì giới hạn đúng một đối tác khác actor và từ chối type không hỗ trợ; nếu group thì xử lý toàn bộ tập hợp, uniqueness/admin/membership policy phù hợp. [ConversationDocument:29-30](../chat-service/src/main/java/com/abug/chat_service/infrastructure/persistence/document/ConversationDocument.java#L29-L30) có unique index nhưng check-then-save vẫn cần xử lý duplicate-key để trả conversation thắng race; xác minh index thực tế.

### P2 — Persist message và socket delivery bị ghép vào cùng success path

[CreateChatMessageService:48-60](../chat-service/src/main/java/com/abug/chat_service/application/usecase/CreateChatMessageService.java#L48-L60) save trước rồi gửi socket đồng bộ; [SendMessageService:23-50](../chat-service/src/main/java/com/abug/chat_service/application/usecase/SendMessageService.java#L23-L50) phụ thuộc SocketIOServer, quét mọi local client và có thể ném lỗi serialization.

Save thành công + socket lỗi khiến API thất bại dù message tồn tại; retry có thể tạo trùng. Trên nhiều node, Mongo session records không tự đưa message đến socket nằm ở node khác.

**Hướng sửa:** message ID/client idempotency, history là source of truth, delivery port + best-effort contract hoặc durable notification intent; khi cần scale, có routing/pubsub theo node/user, không chỉ quét local clients.

### P2 — History không phân trang và domain chưa bảo vệ collection

[ChatMessageQueryService:35](../chat-service/src/main/java/com/abug/chat_service/application/usecase/ChatMessageQueryService.java#L35) tải toàn bộ lịch sử; [ConversationQueryService:25](../chat-service/src/main/java/com/abug/chat_service/application/usecase/ConversationQueryService.java#L25) tải toàn bộ conversation. Cần limit/cursor `(createdDate, id)` và index tương ứng.

[Conversation:46-47](../chat-service/src/main/java/com/abug/chat_service/domain/Conversation.java#L46-L47), [User:67-68](../identity/src/main/java/com/abug/identity/domain/User.java#L67-L68) trả collection trực tiếp. Code bên ngoài có thể thay đổi aggregate mà không đi qua behavior. Dùng defensive copy/immutable view và behavior phù hợp; không thêm abstraction chỉ để tăng số class.

## 4. Những rủi ro cần kiểm chứng thêm

1. **Wire contract Identity → Kafka → Notification:** [OutboxEventPublisher:31](../identity/src/main/java/com/abug/identity/infrastructure/external/messaging/OutboxEventPublisher.java#L31) serialize event thành String, [OutboxPublisher:29](../identity/src/main/java/com/abug/identity/infrastructure/external/messaging/OutboxPublisher.java#L29) gửi String qua JsonSerializer; listener nhận NotificationEvent. Cần contract test actual bytes/type headers để chứng minh conversion đúng, không chỉ mock producer. Config consumer trusted packages `*` cần thu hẹp.
2. **Refresh race:** [AuthenticationService:68-81](../identity/src/main/java/com/abug/identity/application/usecase/AuthenticationService.java#L68-L81) verify rồi save revoked jti; [JpaInvalidatedTokenAdapter:22-23](../identity/src/main/java/com/abug/identity/infrastructure/persistence/adpater/JpaInvalidatedTokenAdapter.java#L22-L23) dùng JPA save. Chưa có cơ chế atomic consume rõ; kiểm thử hai refresh đồng thời. Revocation được giữ ít nhất tới refresh acceptance horizon; hiện valid/refresh duration cùng 3600 nên không khẳng định đã có lỗi TTL do refresh dài hơn.
3. **Version fidelity:** User domain có version nhưng reconstitution/mapper không round-trip; UserEntity chưa có @Version. Không được coi field trong domain là optimistic locking. Nếu cần chống lost update, thêm version end-to-end với migration/test.
4. **Outbox nhiều publisher:** read-pending rồi send/mark không có claim. Duplicate sau ack/trước mark là bình thường với outbox; cần consumer dedup, bounded waits/backoff/visibility. Không kết luận mất event chỉ vì có duplicate window.
5. **Deployment:** service context paths, Gateway rewrite, datasource/schema, Mongo transaction topology, storage volume, secret management và provider timeout cần xác nhận. Config localhost không chứng minh cô lập mạng hay readiness production.

## 5. Clean code và pattern: tối ưu đúng chỗ

- **Layered + Hexagonal + DDD:** controller xử lý transport, application authorize/orchestrate/transaction, domain giữ invariant; adapter giữ framework/provider. Không dùng quy tắc “mọi business logic trong service” đồng thời với rich domain.
- **Đủ abstraction:** có port cho persistence, actor, provider, media/delivery; không bắt mapper và mọi class có interface riêng.
- **Transport leakage:** MultipartFile/Resource trong File application là coupling hiện hữu; tách khi sửa flow, không bắt buộc big-bang rewrite.
- **Concrete dependency:** Chat tạo message nên gọi delivery port, không biết Socket.IO server. Tách JSON mapping theo boundary vì Socket.IO có thể cần Jackson 2 trong khi Boot dùng Jackson 3; không đổi import hàng loạt thiếu kiểm chứng.
- **Copy-paste hygiene:** Chat SecurityConfig có whitelist media download không thuộc chat; package khai báo config không đồng nhất với thư mục; Notification listener đặt dưới web/controller dù là Kafka adapter. Đây là nợ readability, ưu tiên sau security/startup.
- **Error policy:** error code đúng domain, không nuốt provider/DB outage thành business not-found hoặc invalid credential; log context được redaction.
- **Tests:** giữ Identity suite nhưng bổ sung negative policy tests và decoder thật; SQL/locking cần PostgreSQL; wiring cần context; messaging cần actual wire contract; filesystem cần failure-injection/temp dir.

## 6. Skill đã thay đổi

- Thống nhất 9 skill cũ: layered, hexagonal, DDD, transactions, idempotency, security JWT, JPA, REST, testing.
- Thêm `service-architecture`: điểm bắt đầu, map service/source of truth, trade-off, security/reliability gates.
- Thêm `event-driven-messaging`: outbox/inbox, wire contract, claim lease, fencing/retry/recovery; thay link tới skill không có bằng link thật hoặc hướng dẫn inline.
- Thêm skill cho sáu service nghiệp vụ còn lại: Product, Cart, Order, Payment, Fulfillment, Customer; thêm Gateway cho ranh giới edge.
- Không coi cơ chế đề xuất (reservation ledger, durable checkout, provisioning event, carrier integration) là chức năng đã có. Skill chỉ rõ điểm vào code, invariants, failure scenarios và acceptance tests.
- Ví dụ Java cũ là illustrative fragments, không phải code đã được compile trong repo; không copy transaction gọi inventory từ monolith sang microservice và suy ra atomicity.

Xem [skill index](../.agents/skills/README.md).

## 7. Backlog đề xuất

1. **Chặn lỗ hổng:** JWT verification tại từng service; user update/role policy; khóa email relay; bỏ token log. Test direct-service + Gateway.
2. **Làm Notification chạy đúng:** wire result port, sửa SQL/default timestamp, test startup + PostgreSQL + actual Kafka contract.
3. **Chống mất/nhân đôi hiệu ứng:** lease/retry/reconciliation của delivery; upload orphan recovery; stable stock/payment/refund identities.
4. **Chốt nghiệp vụ:** direct/group chat, public/private media, multi-seller checkout, late-payment/expiry/refund, split fulfillment và customer provisioning/privacy.
5. **Tích hợp và vận hành:** versioned contracts, migration, cursor pagination/index, per-service CI, metrics/backlog alerts, E2E happy path + recovery path.

Không có yêu cầu nào ở đây cần nhân bản thêm pattern trước khi sửa security và kiểm chứng các luồng hiện hữu.
