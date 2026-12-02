# OrderSystem skills

Tài liệu dành cho người phát triển và coding agent làm việc trên các service hiện tại. Bắt đầu từ skill kiến trúc chung, rồi chọn skill nghiệp vụ + kỹ thuật theo thay đổi; không load toàn bộ một cách máy móc.

## Thứ tự áp dụng

1. Yêu cầu task, security và invariant nghiệp vụ. Hiểu contract hiện tại; không coi hành vi có lỗ hổng là chuẩn phải giữ.
2. [service-architecture](service-architecture/SKILL.md): source of truth, ranh giới, consistency, failure/recovery và definition of done.
3. [clean-code-solid](clean-code-solid/SKILL.md) + [package-design](package-design/SKILL.md): trách nhiệm, dependency, naming, package/module và refactor an toàn.
4. Skill nghiệp vụ của service: actor, invariant, state machine, tích hợp và test bắt buộc.
5. Skill kỹ thuật liên quan: cách triển khai/test bảo đảm đã chọn.

Layered mô tả trách nhiệm; hexagonal mô tả dependency; DDD mô tả invariant. Không áp dụng các quy tắc mâu thuẫn kiểu “mọi logic ở service” và “mọi logic ở domain”. Không dùng scaffold gốc thay service code. Cơ chế được đề xuất trong skill không phải bằng chứng cơ chế đó đã triển khai.

## Nguyên tắc không đóng băng cấu trúc hiện tại

Folder, package và tên class hiện có là dữ liệu để đánh giá, **không phải chuẩn bắt buộc**. Agent được phép đề xuất và thực hiện refactor cấu trúc trong phạm vi task khi cải thiện cohesion, dependency direction, khả năng tìm hiểu hoặc testability. Những đường dẫn source trong skill nghiệp vụ chỉ là điểm bắt đầu tìm code, cần cập nhật khi code được di chuyển.

Phân biệt:
- **Nguyên tắc:** authorization/invariant, ownership rõ, dependency có chủ đích, không có cycle ngoài ý muốn, transaction/failure semantics đúng.
- **Convention lựa chọn:** feature-first/layer-first, `adapter`/`infrastructure`, `port/in`/`usecase`, suffix class. Chọn theo quy mô và trách nhiệm, không có một cây thư mục chuẩn cho mọi service.
- **Compatibility:** không tự phá API/event/schema đang đúng; thay đổi có chủ đích phải có migration/consumer tests. Package rename cũng cần kiểm scans, reflection, Kafka type headers và build/runtime wiring.

SOLID, KISS, DRY, YAGNI được dùng như tiêu chí thiết kế/review có bằng chứng; không hứa bảo đảm clean code chỉ bằng naming hay số lượng interface. Không tự di chuyển source chỉ vì đọc skill; việc thực thi theo phạm vi task.

## Skill kiến trúc/kỹ thuật

| Skill | Dùng khi |
|---|---|
| [service-architecture](service-architecture/SKILL.md) | Thiết kế/review service, chọn pattern và kiểm tra readiness |
| [clean-code-solid](clean-code-solid/SKILL.md) | SOLID, KISS/DRY/YAGNI, cohesion, naming, interface contracts và review checklist |
| [package-design](package-design/SKILL.md) | Chọn layout, sửa tên/chia package, dependency graph và quy trình move/refactor |
| [layered-architecture](layered-architecture/SKILL.md) | Controller/use case/domain/adapter, DTO, mapping và clean code |
| [hexagonal-architecture](hexagonal-architecture/SKILL.md) | Ports/adapters, dependency direction, transport/persistence isolation |
| [domain-driven-design](domain-driven-design/SKILL.md) | Aggregate, invariant, value object và transition |
| [transactional-patterns](transactional-patterns/SKILL.md) | Local transaction, rollback, concurrency và remote side effects |
| [idempotency-patterns](idempotency-patterns/SKILL.md) | Retry/replay/duplicate commands và effects |
| [event-driven-messaging](event-driven-messaging/SKILL.md) | Kafka wire contract, outbox/inbox, worker lease/recovery |
| [spring-security-jwt](spring-security-jwt/SKILL.md) | JWT verification, actor/owner/admin, refresh và direct service security |
| [spring-data-jpa](spring-data-jpa/SKILL.md) | Relational persistence, mapping fidelity, native SQL, constraints và lock |
| [rest-api-conventions](rest-api-conventions/SKILL.md) | Contract, validation, route rewrite/version, errors và pagination |
| [testing-pyramid](testing-pyramid/SKILL.md) | Unit/slice/integration/contract/concurrency và negative security tests |

## Skill cho các service còn lại

| Service | Skill | Trọng tâm |
|---|---|---|
| Product | [product-service](product-service/SKILL.md) | Catalog authority, seller scope, reservation/settlement idempotency |
| Cart | [cart-service](cart-service/SKILL.md) | Buyer scope, provisional pricing, quantity/concurrency, checkout handoff |
| Order | [order-service](order-service/SKILL.md) | Snapshot, lifecycle, payment/expiry race, durable stock coordination |
| Payment | [payment-service](payment-service/SKILL.md) | VNPay verification, exact money, callback/refund/reconciliation |
| Shipment | [shipment-service](shipment-service/SKILL.md) | Fulfilment identity, transitions, carrier events/labels/recovery |
| Profile | [profile-service](profile-service/SKILL.md) | Self-service/privacy, provisioning, avatar partial failures |
| API Gateway | [api-gateway-service](api-gateway-service/SKILL.md) | Reactive edge, method/path allowlist, rewrite, trust và errors |

Bốn service mẫu chưa có skill nghiệp vụ riêng trong lượt này vì yêu cầu nhắm tới các service còn lại. Guardrails rút từ chúng đã được đưa vào kiến trúc, security, messaging và testing. Khi cần triển khai luồng mới ở service mẫu, đọc thêm [báo cáo review](../../docs/architecture-review.md) và source hiện tại; không nhân bản lỗi của mẫu.

## Cách giao task

Ví dụ: “Sửa reserve/settle trong `product/`; dùng product-service + clean-code-solid + transactional-patterns + idempotency-patterns; refactor trách nhiệm/package nếu có lý do, giữ external contract còn đúng hoặc nêu migration, thêm test PostgreSQL cho retry/concurrent settlement.”

Mỗi skill có `SKILL.md` với YAML `name`/`description`. Metadata UI trong `agents/openai.yaml` của các skill cũ là tùy chọn, không phải điều kiện thực thi. Các examples/templates Java có thể là fragment và cần adaptation/compile trong service đích, không tự coi là đã được kiểm thử. Khả năng tự discovery/invoke phụ thuộc harness đang dùng; việc có file trong `.agents/skills/` không chứng minh session đã đăng ký slash command. Có thể yêu cầu agent đọc trực tiếp file skill tương ứng.
