# OrderSystem

Backend cho một hệ thống thương mại điện tử, được phát triển theo hướng microservices.

> **Trạng thái:** personal project đang trong quá trình phát triển và hoàn thiện tích hợp; chưa triển khai production.

## Hành trình dự án

Dự án ban đầu bắt đầu từ một bộ khung monolith được tạo với AI. Sau đó, kiến trúc được refactor thủ công thành các Spring Boot service theo từng mảng nghiệp vụ. Việc tách service và hoàn thiện giao tiếp giữa chúng vẫn đang được tiếp tục.

Các service hiện tại nằm trong những thư mục riêng bên dưới. `src/` và `pom.xml` ở thư mục gốc là scaffold monolith ban đầu, không phải mã nguồn hay build entry point của kiến trúc service hiện tại.

## Các service

| Service | Port local | Trách nhiệm hiện có |
|---|---:|---|
| `api-gateway` | 8888 | Gateway WebFlux, định tuyến `/api/v1/**` đến các service và kiểm tra bearer token thông qua Identity. |
| `identity` | 8080 | Tài khoản, đăng nhập, JWT, refresh/logout, role và permission; phát sự kiện email qua Kafka. |
| `product` | 8081 | Catalog sản phẩm, truy vấn/phân trang, cập nhật tồn kho và các endpoint nội bộ cho reserve/settle stock. |
| `cart` | 8082 | Quản lý giỏ hàng; gọi Product qua OpenFeign để lấy dữ liệu sản phẩm. |
| `order` | 8083 | Truy vấn và hủy đơn hàng, cùng logic nghiệp vụ vòng đời order. |
| `payment` | 8084 | Payment attempt, callback VNPay, refund và worker đối soát trạng thái thanh toán. |
| `shipment` | 8085 | Quản lý shipment, tracking, tính phí và tạo nhãn vận chuyển. |
| `notification` | 8086 | Nhận event Kafka và gửi email qua Brevo. |
| `file-service` | 8087 | Upload/download file, lưu metadata trong MongoDB và file trên local storage. |
| `chat-service` | 8088 | Các use case hội thoại và lưu trữ MongoDB; service vẫn đang phát triển. |
| `profile` | 8089 | Hồ sơ người dùng, cập nhật thông tin cá nhân/avatar và tìm kiếm. |

Gateway dùng các route dạng `/api/v1/{service}/...`, ví dụ `/api/v1/product/...` hoặc `/api/v1/identity/...`. Các route và địa chỉ upstream hiện được cấu hình cho môi trường local trong `api-gateway/src/main/resources/application.yaml`.

## Kiến trúc và giao tiếp

- Mỗi service được tổ chức thành một Maven/Spring Boot application riêng; build và chạy độc lập là mục tiêu, nhưng trạng thái hoàn thiện còn khác nhau giữa các service.
- Các service đang theo hướng phân lớp `application`, `domain`, `infrastructure`; một số service dùng ports/adapters để tách use case khỏi persistence, HTTP và framework.
- OpenFeign được dùng cho một số giao tiếp đồng bộ giữa service, ví dụ Cart lấy dữ liệu từ Product.
- Kafka được dùng cho luồng event bất đồng bộ Identity → Notification. Identity ghi outbox event khi tạo user; publisher gửi event đến topic `notification-delivery`.
- Gateway xác thực request bằng cách gọi Identity introspection, ngoại trừ các route được cấu hình public.
- PostgreSQL/JPA được dùng ở các service dữ liệu quan hệ; MongoDB được cấu hình cho File và Chat.

**Lưu ý về mức độ hoàn thiện:** việc tách code thành nhiều service chưa đồng nghĩa mọi ranh giới đã độc lập hoàn toàn. Cấu hình hiện tại chưa chứng minh mô hình database-per-service; một số service còn dùng chung hoặc cần được cấu hình lại datasource. Không giả định có distributed transaction, Saga hay đảm bảo exactly-once giữa các service.

## Công nghệ

- Java 21, Maven, Spring Boot 4.x
- Spring Cloud Gateway (WebFlux), OpenFeign
- Spring Security, JWT, token introspection
- Spring Data JPA, PostgreSQL, MongoDB
- Apache Kafka
- JUnit, Mockito, Spring Boot Test
- Docker Compose cho một số dependency phục vụ local development

## Chạy local

### Yêu cầu

- JDK 21
- Maven
- Docker Compose nếu cần chạy PostgreSQL, Kafka hoặc MongoDB

Các service là project riêng, vì vậy hãy chạy Maven bên trong thư mục service cần làm việc. Ví dụ:

```powershell
cd identity
mvn spring-boot:run
```

Chạy các service khác theo cách tương tự bằng cách đổi thư mục, ví dụ `api-gateway`, `product` hoặc `notification`. Gateway được cấu hình để trỏ đến các service trên `localhost` theo bảng port ở trên.

### Dependency local

`compose.yml` khai báo PostgreSQL, Kafka và MongoDB:

```powershell
docker compose up -d
```

Compose hiện chỉ khởi chạy dependency, không build hoặc chạy các Spring Boot service. Cấu hình local trong một số service chưa đồng bộ hoàn toàn với Compose — ví dụ port/database PostgreSQL và database được khai báo — nên cần đối chiếu `compose.yml` với `application.yaml` hoặc `application.properties` của service trước khi khởi chạy. Các giá trị mẫu trong cấu hình Compose chỉ dành cho development; không dùng chúng hoặc signing key mẫu cho môi trường thật.

Một số cấu hình cần thiết tùy service:

- URL, username và password PostgreSQL; tạo database tương ứng với cấu hình của service.
- Kafka bootstrap server, hiện cấu hình local là `localhost:9094`.
- MongoDB URI.
- `BREVO_API_KEY` cho luồng gửi email.
- Thư mục lưu file và URL public/download của File Service.
- Địa chỉ upstream của các service trong Gateway và OpenFeign.

## Kiểm thử và build

Chạy build hoặc test từ thư mục của từng service, không chạy từ thư mục gốc:

```powershell
cd product
mvn test
```

Test suite và mức độ bao phủ khác nhau giữa các service. Việc chạy test riêng lẻ không thay thế kiểm thử tích hợp end-to-end qua Gateway, Kafka và các dependency thật.

## Phạm vi hiện tại

- Các service và một phần API/use case đã được tách theo domain nghiệp vụ.
- Một số luồng đã có kết nối kỹ thuật giữa service, nhưng toàn bộ hành trình mua hàng từ catalog/cart đến order, payment và shipment vẫn cần được tích hợp và xác minh end-to-end.
- Cấu hình đang hướng đến local development; chưa có bằng chứng về triển khai production, khả năng chịu tải, monitoring hay vận hành production.
- Chưa có migration dữ liệu được xác nhận từ scaffold monolith sang các service hiện tại.

Đây là dự án đang xây dựng để thực hành thiết kế backend và quá trình refactor từ monolith sang microservices; không đại diện cho một hệ thống đã được đưa vào sử dụng thực tế.
