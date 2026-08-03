# Hướng dẫn Cài đặt & Sử dụng Backend (Infra-Cloud)

Backend của dự án **Infra-Cloud** được xây dựng bằng framework **Spring Boot** (Java 17), quản lý phụ thuộc bằng **Maven** và sử dụng cơ sở dữ liệu **MySQL**. Tài liệu này hướng dẫn cách cấu hình, chạy dự án trên môi trường Local (Dev) và bằng Docker (Production/Staging).

---

## 1. Yêu cầu hệ thống (Prerequisites)
Để chạy được source code backend, máy của bạn cần cài đặt:
- **Java Development Kit (JDK) 17**
- **Maven 3.8+** (hoặc dùng `mvnw` có sẵn trong source code)
- **MySQL Server 8.0+**
- **Docker & Docker Compose** (Nếu muốn chạy toàn bộ qua container)
- **IDE khuyên dùng:** IntelliJ IDEA, Eclipse, hoặc VS Code.

---

## 2. Các công nghệ & Thư viện chính
Dự án sử dụng các thư viện chính (được định nghĩa trong `pom.xml`):
- **Spring Boot 3.5.x:** (Web, Data JPA, Security, Mail, Validation)
- **JJWT (0.11.5):** Xác thực người dùng bằng JSON Web Token.
- **JSch (0.1.55):** Hỗ trợ kết nối SSH để giao tiếp trực tiếp với các node/máy chủ vật lý.
- **Lombok:** Giảm thiểu boilerplate code (Getter, Setter, Constructor).
- **MySQL Connector J:** Trình điều khiển kết nối DB.

---

## 3. Chạy Backend trên Môi trường Local (Development)

Cách này thường dùng khi bạn đang code và muốn test trực tiếp.

### Bước 3.1: Chuẩn bị Cơ sở dữ liệu (MySQL)
Mặc định theo cấu hình `application-dev.yml`, ứng dụng trỏ tới DB MySQL tại `localhost:3306`.
- Bạn cần đảm bảo MySQL đang chạy và tài khoản root (hoặc tài khoản tương đương) đang hoạt động.
- Thông số mặc định (bạn có thể tự đổi trong `infra/src/main/resources/application-dev.yml`):
  ```yaml
  datasource:
    url: jdbc:mysql://localhost:3306/infracloud_stg?createDatabaseIfNotExist=true
    username: root
    password: root
  ```
- *Lưu ý:* `createDatabaseIfNotExist=true` sẽ tự động tạo database `infracloud_stg` nếu chưa có. `ddl-auto: update` sẽ tự động tạo các bảng dựa trên Entity.

### Bước 3.2: Khởi chạy ứng dụng
Mở Terminal, di chuyển vào thư mục chứa backend (`infra`) và chạy lệnh:
```bash
cd d:/WorkSpaceD/project/infra-cloud/infra

# Nếu máy đã cài maven
mvn spring-boot:run

# Hoặc nếu dùng Wrapper (khuyên dùng)
./mvnw spring-boot:run    # (Mac/Linux)
mvnw.cmd spring-boot:run  # (Windows)
```

Ứng dụng sẽ khởi động và lắng nghe ở cổng **8080** (mặc định).
Bạn có thể truy cập API tại: `http://localhost:8080/api/...`

---

## 4. Triển khai bằng Docker Compose (Staging / Production)

Nếu bạn không muốn cài đặt các phần mềm phức tạp trên máy (như MySQL, Java), bạn có thể dựng lên toàn bộ hệ thống (DB, Backend, Frontend) bằng 1 lệnh duy nhất.

### Bước 4.1: Chuẩn bị file biến môi trường (`.env`)
Đảm bảo bạn có file `.env` ở cùng cấp với `docker-compose.yml` (Thư mục root của project `d:/WorkSpaceD/project/infra-cloud/`). File `.env` chứa các biến môi trường cần thiết như:
```env
# Database Settings
DB_NAME=infracloud_stg
DB_USER=root
DB_PASSWORD=root
DB_ROOT_PASSWORD=root

# Backend App Settings
SPRING_PROFILES_ACTIVE=dev
SPRING_DATASOURCE_URL=jdbc:mysql://database:3306/infracloud_stg?createDatabaseIfNotExist=true
SPRING_DATASOURCE_USERNAME=root
SPRING_DATASOURCE_PASSWORD=root
JWT_SECRET_KEY=9a4f2c8d3b7a1e6f45c8a0b3f267d8b1d4e6f3c8a9d2b5f8e3a9c8b5f6v8a3d9
# ... (và các thông số Frontend / Mail khác)
```

> [!WARNING]
> Chú ý ở Docker, hostname của DB là `database` thay vì `localhost`.

### Bước 4.2: Build và chạy container
Tại thư mục gốc của dự án, chạy lệnh:
```bash
docker-compose up -d --build
```
Hệ thống sẽ chạy 3 container:
1. `infra-db`: Chạy MySQL ở port mặc định (Dữ liệu mount ra ngoài qua volume `db_data`).
2. `infra-backend`: API Server chạy ở cổng `8080`.
3. `infra-frontend`: Giao diện chạy ở cổng `3000`.

---

## 5. Những cấu hình cốt lõi cần lưu ý (`application.yml`)

### JWT Authentication
Quản lý bảo mật phiên đăng nhập, sửa trong file properties nếu muốn đổi thời hạn token:
```yaml
jwt:
  secret-key: [MÃ_BẢO_MẬT_SIÊU_DÀI]
  access-token: 1800000       # Token sống 30 phút (ms)
  refresh-token: 700000000    # Refresh token sống vài ngày
```

### Background Jobs (Schedules)
Backend có tích hợp bộ lập lịch (Scheduler) chạy ngầm để quản lý tài nguyên tự động:
- **Đồng bộ Server (`schedule.server.fixed-rate`):** Quét trạng thái server vật lý mỗi 30 giây.
- **Cân bằng tải - Rebalance (`schedule.server.rebalance`):** Cứ 30 giây kiểm tra một lần. Nếu Server bị quá tải (RAM/CPU > 75%), hệ thống sẽ kích hoạt hàm tự động Migrate (di chuyển) VM sang server khác (tối đa 3 lần di chuyển mỗi chu kỳ).
- **Đồng bộ Firewall:** Áp dụng các Rule mạng mỗi 5 phút (300000ms).

### Email SMTP
Chức năng gửi mail thông báo/OTP hiện dùng Gmail:
```yaml
  mail:
    host: smtp.gmail.com
    port: 587
    username: quangphu2050@gmail.com
    password: [APP_PASSWORD] # Sử dụng App Password của Google, không phải pass gốc.
```

> [!TIP]
> **Thư mục Uploads:** File đính kèm, hoặc image của user được lưu ngầm tại folder `./infra/uploads`. Khi deploy bằng Docker, folder này được map trực tiếp ra ngoài để tránh mất dữ liệu.


## 6. Các chức năng

### 6.1. Tạo máy ảo

Xem chi tiết tại: <a href='./docs/flow/create-vm-flow.md'>Flow tạo máy ảo<a/>