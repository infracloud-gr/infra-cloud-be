# HỆ THỐNG BILLING CLOUD INFRASTRUCTURE (PAY-AS-YOU-GO WALLET & PAYOS VIETQR)

> **Phiên bản:** 2.0  
> **Phân hệ:** Billing & Metering Engine (`infra-cloud-be` & `infra-cloud-fe`)  
> **Kiến trúc:** Micro-services & Event-Driven, Mô hình Prepaid Metered Pay-As-You-Go  
> **Cổng thanh toán:** PayOS (Open Banking VietQR / NAPAS 247)

---

## MỤC LỤC
1. [TỔNG QUAN (OVERVIEW)](#1-tổng-quan-overview)
   - [1.1. Mục tiêu phân hệ Billing](#11-mục-tiêu-phân-hệ-billing)
   - [1.2. Cổng thanh toán tích hợp (PayOS VietQR)](#12-cổng-thanh-toán-tích-hợp-payos-vietqr)
2. [KIẾN TRÚC & CÁC SƠ ĐỒ LUỒNG XỬ LÝ (ARCHITECTURE & DATA FLOWS)](#2-kiến-trúc--các-sơ-đồ-luồng-xử-lý-architecture--data-flows)
   - [2.1. Luồng 1: Quy trình Nạp tiền & Khớp lệnh VietQR PayOS (Sequence Diagram)](#21-luồng-1-quy-trình-nạp-tiền--khớp-lệnh-vietqr-payos-sequence-diagram)
   - [2.2. Luồng 2: Cơ chế Đối soát Đa kênh Webhook, Active Sync & Khẩn cấp (Flowchart)](#22-luồng-2-cơ-chế-đối-soát-đa-kênh-webhook-active-sync--khẩn-cấp-flowchart)
   - [2.3. Luồng 3: Vòng đời Đo đếm Máy ảo theo Giây (VM Metering Session Lifecycle Flowchart)](#23-luồng-3-vòng-đời-đo-đếm-máy-ảo-theo-giây-vm-metering-session-lifecycle-flowchart)
   - [2.4. Luồng 4: Chu kỳ Quyết toán cước định kỳ Time-Bucket hàng giờ (Hourly Billing Engine Flowchart)](#24-luồng-4-chu-kỳ-quyết-toán-cước-định-kỳ-time-bucket-hàng-giờ-hourly-billing-engine-flowchart)
   - [2.5. Luồng 5: Giám sát Số dư, Cảnh báo 1 Giờ & Ngắt máy bảo vệ nợ xấu (Flowchart)](#25-luồng-5-giám-sát-số-dư-cảnh-báo-1-giờ--ngắt-máy-bảo-vệ-nợ-xấu-flowchart)
3. [CHI TIẾT KỸ THUẬT (TECHNICAL DETAILS)](#3-chi-tiết-kỹ-thuật-technical-details)
   - [3.1. Sơ đồ Thực thể Liên kết Cơ sở dữ liệu (Database ERD Diagram)](#31-sơ-đồ-thực-thể-liên-kết-cơ-sở-dữ-liệu-database-erd-diagram)
   - [3.2. Cấu trúc chi tiết các Bảng dữ liệu (Database Schema)](#32-cấu-trúc-chi-tiết-các-bảng-dữ-liệu-database-schema)
   - [3.3. Danh sách REST Endpoints & Payloads mẫu (API Specifications)](#33-danh-sách-rest-endpoints--payloads-mẫu-api-specifications)
   - [3.4. Cấu hình Biến môi trường (Environment Variables)](#34-cấu-hình-biến-môi-trường-environment-variables)
4. [HƯỚNG DẪN THIẾT LẬP & KỊCH BẢN KIỂM THỬ (SETUP & TESTING)](#4-hướng-dẫn-thiết-lập--kịch-bản-kiểm-thử-setup--testing)
   - [4.1. Thiết lập tài khoản PayOS & Lấy mã khóa](#41-thiết-lập-tài-khoản-payos--lấy-mã-khóa)
   - [4.2. Cấu hình kiểm thử Webhook tại Localhost qua ngrok](#42-cấu-hình-kiểm-thử-webhook-tại-localhost-qua-ngrok)
   - [4.3. Bảng kịch bản kiểm thử trọng yếu (Test Scenarios Matrix)](#43-bảng-kịch-bản-kiểm-thử-trọng-yếu-test-scenarios-matrix)

---

## 1. TỔNG QUAN (OVERVIEW)

### 1.1. Mục tiêu phân hệ Billing
Hạ tầng điện toán đám mây (Cloud IaaS) tiêu hao tài nguyên phần cứng liên tục. Phân hệ Billing được thiết kế nhằm giải quyết bài toán kinh tế theo mô hình **Prepaid Metered Pay-As-You-Go (Ví trả trước - Đo đếm thực tế theo giờ)**:

1. **Bảo toàn dòng tiền & Xóa bỏ nguy cơ nợ xấu (Zero Bad Debt):**
   - Khách hàng nạp tiền trước vào tài khoản nội bộ (`user_wallet`).
   - Toàn bộ dịch vụ tiêu dùng (vCPU, RAM, Storage) được định kỳ quyết toán và trừ trực tiếp từ số dư ví. Khi số dư cạn, hệ thống tự động khóa tài nguyên ngăn phát sinh nợ quá hạn.
2. **Độ mịn tính cước Compute theo từng giây (Per-second Compute Metering):**
   - Tài nguyên tính toán (vCPU, RAM) chỉ phát sinh phí khi máy ảo thực sự ở trạng thái **`RUNNING`**.
   - Khi người dùng tắt máy (`STOPPED`/`INACTIVE`), hệ thống lập tức chốt phiên đo đếm (`vm_usage_session`) và ngừng tính cước Compute ngay tại giây đó.
3. **Duy trì chi phí lưu trữ dữ liệu 24/7 (Storage Retention 24/7):**
   - Khác với Compute, dữ liệu ổ đĩa (Ceph Root Disk và Data Volumes) vẫn chiếm dụng block vật lý trên cụm lưu trữ phân tán Ceph Storage Cluster ngay cả khi máy ảo đang tắt.
   - Do đó, cước lưu trữ đĩa (GB/giờ) được tính liên tục 24/7 cho đến khi người dùng chủ động xóa vĩnh viễn máy ảo hoặc volume.
4. **Bảo vệ tài khoản và tài nguyên khách hàng đa tầng:**
   - **Cảnh báo sớm:** Thuật toán tính toán tốc độ tiêu hao tiền tức thời (Burn Rate). Khi thời gian duy trì ước tính $\le 1$ giờ, hệ thống lập tức gửi cảnh báo Realtime (SSE) và Email thông báo.
   - **Tắt máy an toàn khi hết tiền (Auto Cut-off):** Khi số dư ví chạm $0$ VNĐ, hệ thống tạm dừng ví (`SUSPENDED`), thực hiện ngắt mềm (Graceful Shutdown) toàn bộ máy ảo và bảo toàn nguyên vẹn ổ đĩa trong 7 ngày để khách hàng nạp tiền kích hoạt lại mà không bị mất dữ liệu.

---

### 1.2. Cổng thanh toán tích hợp (PayOS VietQR)
Dự án tích hợp cổng thanh toán **PayOS** (nền tảng Open Banking kết nối trực tiếp mạng lưới chuyển mạch quốc gia **NAPAS 247** và hơn 40 ngân hàng thương mại Việt Nam):

| Tiêu chí | Đặc điểm kỹ thuật của PayOS VietQR | Lợi ích cho hệ thống Cloud |
| :--- | :--- | :--- |
| **Phương thức thanh toán** | Quét mã **VietQR động** chuẩn quốc tế **EMVCo** | Khách hàng dùng bất kỳ App Ngân hàng nào (VCB, MB, TCB, VPB, ACB...) hoặc ví điện tử để quét mã thanh toán 24/7 tức thì |
| **Tự động điền dữ liệu** | Chuỗi QR nhúng sẵn: Số tài khoản nhận, Ngân hàng, Số tiền và **Mã tham chiếu độc bản** | Triệt tiêu 100% sai sót do người dùng nhập sai số tài khoản hoặc sai nội dung chuyển khoản |
| **Chi phí giao dịch** | **0 VNĐ / giao dịch** (Miễn phí hoàn toàn) | Tối ưu biên lợi nhuận, không mất 1.5% - 3.5% như cổng thẻ quốc tế (Visa/Mastercard/Stripe) |
| **Dòng tiền luân chuyển** | **Tiền chuyển thẳng 100% vào tài khoản ngân hàng doanh nghiệp** | Không bị giam giữ vốn (T+3 / T+7) như các cổng thanh toán trung gian truyền thống |
| **Tốc độ khớp lệnh** | Biến động số dư tức thời từ **1 đến 3 giây** | Hệ thống tự động ghi sổ ví và mở khóa dịch vụ gần như ngay lập tức |

---

## 2. KIẾN TRÚC & CÁC SƠ ĐỒ LUỒNG XỬ LÝ (ARCHITECTURE & DATA FLOWS)

---

### 2.1. Luồng 1: Quy trình Nạp tiền & Khớp lệnh VietQR PayOS (Sequence Diagram)
Sơ đồ tuần tự thể hiện toàn bộ vòng đời của một giao dịch nạp tiền: từ lúc người dùng yêu cầu trên giao diện Web, qua cổng thanh toán PayOS, xử lý chuyển mạch NAPAS, cho tới khi tiền được ghi nhận vào cơ sở dữ liệu và phản hồi thời gian thực qua Server-Sent Events (SSE).

![Hệ Thống Thanh Toán / Nạp Tiền (Billing - Topup) - Luồng Chi Tiết với PayOS](image.png)

```mermaid
sequenceDiagram
    autonumber
    actor User as Khách hàng (User)
    participant Client as Web App (React TS)
    participant BE as Backend Server (Spring Boot)
    participant PayOS as Cổng thanh toán PayOS
    participant Bank as Ngân hàng & NAPAS 247
    participant DB as MySQL Database
    participant SSE as SSE Event Stream

    %% Bước 1: Khởi tạo đơn nạp
    User->>Client: Nhập số tiền (VD: 100.000 đ) & Bấm "Tạo mã nạp tiền"
    Client->>BE: POST /api/billing/v1/topup { amount: 100000, description: "..." }
    Note over BE: Sinh orderCode độc bản 13 chữ số<br/>Tạo mã tham chiếu memo duy nhất
    BE->>PayOS: Gọi SDK: paymentRequests().create(PaymentData)
    PayOS-->>BE: Trả về PaymentLink: checkoutUrl, qrCode chuỗi EMVCo
    BE->>DB: INSERT INTO topup_order (orderCode, amount, status: 'PENDING')
    BE-->>Client: Trả về TopupOrder (checkoutUrl, qrCode ảnh VietQR)
    
    %% Bước 2: Hiển thị và Lắng nghe
    Client->>User: Hiển thị Modal VietQR kèm đồng hồ đếm ngược 15 phút
    Client->>SSE: Đăng ký kênh: /api/sse-event/v1/subscribe/billing:{userId}
    Client->>BE: (Kênh Polling dự phòng): GET /api/billing/v1/topup/{orderCode} mỗi 3 giây

    %% Bước 3: Khách quét mã chuyển khoản
    User->>Bank: Mở App Ngân hàng (MB, VCB...) -> Quét mã VietQR
    Note over Bank: Chuỗi QR tự điền chính xác:<br/>- STK Nhận & Tên thụ hưởng<br/>- Số tiền: 100.000 đ<br/>- Nội dung: CSLUNEQ3NO0 NAP VI...
    User->>Bank: Xác nhận chuyển tiền (OTP / FaceID)
    Bank->>Bank: Chuyển mạch NAPAS 247 thành công
    Bank-->>PayOS: Bắn tin biến động số dư tài khoản đích

    %% Bước 4: Khớp lệnh & Đối soát (Hybrid: Webhook HOẶC Active Sync)
    alt Kênh chính: PayOS gửi Webhook (Production có Public IP)
        PayOS->>BE: POST /api/billing/v1/webhook/payos (Payload + Signature)
        Note over BE: Xác thực chữ ký điện tử HMAC SHA-256<br/>với PAYOS_CHECKSUM_KEY
    else Kênh phụ: Active Sync Polling (Môi trường Dev / Localhost)
        Client->>BE: GET /api/billing/v1/topup/{orderCode}
        BE->>PayOS: Chủ động tra cứu: payOS.paymentRequests().get(orderCode)
        PayOS-->>BE: Trả về trạng thái thanh toán PAID
    end

    %% Bước 5: Cập nhật cơ sở dữ liệu & Sổ cái kép
    Note over BE,DB: Bắt đầu Transaction Quản lý dòng tiền
    BE->>DB: Kiểm tra trạng thái đơn: Nếu đã 'SUCCESS' -> Dừng (Chống cộng 2 lần)
    BE->>DB: UPDATE topup_order SET orderStatus = 'SUCCESS', paid_at = NOW()
    BE->>DB: UPDATE user_wallet SET balance = balance + 100000, version = version + 1
    BE->>DB: INSERT INTO wallet_transaction (type: 'TOPUP_PAYOS', amount: +100000)
    Note over BE,DB: Commit Transaction thành công

    %% Bước 6: Thông báo thời gian thực đến Client
    BE->>SSE: Dispatch sự kiện 'TOPUP_SUCCESS' kèm số dư mới
    SSE-->>Client: Đẩy dữ liệu Realtime về giao diện
    Client-->>User: Tắt Modal QR, hiển thị Popup "Nạp tiền thành công", nhảy số dư tức thì!
```

---

### 2.2. Luồng 2: Cơ chế Đối soát Đa kênh Webhook, Active Sync & Khẩn cấp (Flowchart)
Sơ đồ thuật toán thể hiện sự phối hợp chặt chẽ giữa 3 kênh đối soát đảm bảo **không bao giờ bị nghẽn tiền**:

```mermaid
flowchart TD
    Start([Bắt đầu: Khách hàng chuyển khoản thành công]) --> ChannelCheck{Tín hiệu đến từ kênh nào?}

    %% Kênh Webhook
    ChannelCheck -->|Kênh 1| WebhookCall[PayOS gọi Webhook: POST /webhook/payos]
    WebhookCall --> VerifySig{Xác thực chữ ký<br/>HMAC SHA256?}
    VerifySig -- Không hợp lệ --> RejectSig[Từ chối 400 Bad Request - Cảnh báo giả mạo]
    VerifySig -- Hợp lệ --> QueryOrder1[Tìm TopupOrder theo orderCode]

    %% Kênh Active Sync Polling
    ChannelCheck -->|Kênh 2| SyncCall[Client Polling: GET /topup/{orderCode}]
    SyncCall --> QueryPayOS[Backend gọi PayOS API: paymentRequests.get]
    QueryPayOS --> CheckPaid{Trạng thái PayOS<br/>là PAID?}
    CheckPaid -- Chưa thanh toán --> ReturnPending[Trả về trạng thái PENDING cho Client tiếp tục đợi]
    CheckPaid -- Đã thanh toán --> QueryOrder1

    %% Kênh Khẩn cấp
    ChannelCheck -->|Kênh 3| ManualCall[Admin/User gọi POST /topup/{orderCode}/confirm]
    ManualCall --> QueryPayOS

    %% Khâu xử lý Idempotency và Ghi sổ
    QueryOrder1 --> CheckStatus{Trạng thái đơn hiện tại<br/>đã là SUCCESS?}
    CheckStatus -- Đã là SUCCESS --> SkipCredit[BỎ QUA - Đảm bảo tính Idempotent<br/>Không bao giờ cộng tiền 2 lần]
    CheckStatus -- Đang PENDING --> ExecuteTx[Bắt đầu @Transactional Database]

    ExecuteTx --> UpdateOrder[Cập nhật TopupOrder: status = 'SUCCESS', paidAt = NOW]
    UpdateOrder --> UpdateWallet[Tăng số dư user_wallet với @Version Optimistic Lock]
    UpdateWallet --> InsertTx[Ghi sổ cái bất biến: wallet_transaction]
    InsertTx --> TriggerSSE[Bắn sự kiện Realtime SSE: TOPUP_SUCCESS]
    TriggerSSE --> Done([Hoàn tất: Khách nhận tiền vào ví])
```

---

### 2.3. Luồng 3: Vòng đời Đo đếm Máy ảo theo Giây (VM Metering Session Lifecycle Flowchart)
Sơ đồ thể hiện cơ chế đo đếm thời gian chạy thực tế theo giây của máy ảo:

```mermaid
flowchart TD
    subgraph VM_Creation_Start ["1. Khi Khởi tạo hoặc Bật máy ảo (VM Start)"]
        CreateEvent([Sự kiện: VM khởi tạo hoặc Bật máy]) --> CheckSession{Đã có session<br/>đang mở?}
        CheckSession -- Chưa có --> OpenSession[Tạo bản ghi mới trong vm_usage_session:<br/>- started_at = NOW<br/>- stopped_at = NULL<br/>- running_seconds = NULL<br/>- Ghi nhận vCPU & RAM hiện hành]
        CheckSession -- Đã có --> KeepSession[Giữ nguyên session đang mở]
    end

    subgraph VM_Running ["2. Trạng thái Đang hoạt động (RUNNING)"]
        OpenSession --> StateRunning[Máy ảo tiêu thụ Compute vCPU & RAM]
    end

    subgraph VM_Stop_Delete ["3. Khi Tắt máy ảo hoặc Xóa máy ảo (VM Stop / Delete)"]
        StateRunning --> StopEvent([Sự kiện: Tắt máy turnOff hoặc Xóa VM delete])
        StopEvent --> FindRunningSession[Tìm vm_usage_session có stopped_at = NULL]
        FindRunningSession --> CloseSession[Chốt phiên đo đếm:<br/>- stopped_at = NOW<br/>- running_seconds = Duration.between startedAt, stoppedAt<br/>Lưu vào Database]
        CloseSession --> StopMetering([Dừng tính cước Compute ngay lập tức])
    end

    subgraph Storage_Continuous ["4. Cước Lưu trữ Ổ đĩa (Ceph Storage Retention)"]
        DiskNote[Ổ đĩa Root 24GB + Volume gắn thêm<br/>vẫn chiếm block trên cụm Ceph 24/7] --> Billed247[Vẫn tiếp tục tính cước Storage<br/>cho đến khi Xóa vĩnh viễn]
    end
```

---

### 2.4. Luồng 4: Chu kỳ Quyết toán cước định kỳ Time-Bucket hàng giờ (Hourly Billing Engine Flowchart)
Sơ đồ chi tiết chu trình quét cước tự động diễn ra vào phút thứ 00 của mỗi giờ:

```mermaid
flowchart TD
    Start([Cron Trigger: 0 0 * * * ? - Chạy phút 00 mỗi giờ]) --> InitWindow[Xác định cửa sổ quyết toán:<br/>windowStart = Giờ trước : 00<br/>windowEnd = Giờ hiện tại : 00]
    InitWindow --> InitBatch[Phân trang User: Đọc từng chunk 100 ví từ user_wallet]

    InitBatch --> ProcessUser{Duyệt từng User}
    ProcessUser --> CheckIdempotent{Đã có bản ghi<br/>HourlyBillingRecord<br/>cho khung giờ này chưa?}

    CheckIdempotent -- Đã quyết toán --> SkipUser[Bỏ qua User này - Đảm bảo Idempotency]
    CheckIdempotent -- Chưa quyết toán --> CalcEngine[MeteringCalculationEngine:]

    CalcEngine --> SubCalc1[1. Đo thời gian Compute:<br/>Tính tổng số giây giao thoa của các vm_usage_session trong khung giờ<br/>Cost = sum seconds * vcpuPrice/3600 + ramPrice/3600]
    CalcEngine --> SubCalc2[2. Đo dung lượng Storage:<br/>Tổng GB = RootDisk các VM chưa xóa + Dung lượng Volume chưa xóa<br/>Cost = totalGb * storagePriceHour]

    SubCalc1 & SubCalc2 --> SumCost[Tổng cước = Cost Compute + Cost Storage]
    SumCost --> HasCost{Tổng cước > 0?}
    
    HasCost -- Không --> NextUser[Chuyển sang User tiếp theo]
    HasCost -- Có --> DeductWallet[WalletLedgerService.deductFundsWithRetry:<br/>- Khóa lạc quan @Version<br/>- Tự động Retry tối đa 5 lần nếu có xung đột<br/>- Trừ tiền balance user_wallet<br/>- Ghi bản ghi sổ cái wallet_transaction]

    DeductWallet --> SaveRecord[INSERT INTO hourly_billing_record:<br/>- billingHour = windowEnd<br/>- computeAmount, storageAmount, totalAmount<br/>- runningVmSeconds, totalStorageGb<br/>- billingStatus: SUCCESS hoặc INSUFFICIENT_FUNDS]

    SaveRecord --> CheckDepleted{Số dư sau khi trừ<br/>có <= 0 VNĐ?}
    CheckDepleted -- Còn tiền --> CheckAlert[Chuyển sang bước kiểm tra Burn Rate cảnh báo 1 giờ]
    CheckDepleted -- Cạn tiền <= 0 --> DepletionRoutine[KÍCH HOẠT QUY TRÌNH NGẮT MÁY BẢO VỆ NỢ]

    DepletionRoutine --> NextUser
    CheckAlert --> NextUser
    NextUser --> HasMoreUser{Còn user trong chunk<br/>hoặc trang tiếp theo?}
    HasMoreUser -- Còn --> ProcessUser
    HasMoreUser -- Hết --> FinishJob([Kết thúc chu kỳ quyết toán cước])
```

---

### 2.5. Luồng 5: Giám sát Số dư, Cảnh báo 1 Giờ & Ngắt máy bảo vệ nợ xấu (Flowchart)
Sơ đồ thuật toán giám sát tài khoản độc lập giúp bảo vệ người dùng và nhà cung cấp:

```mermaid
flowchart TD
    subgraph Job_Monitor ["Job Giám Sát Cảnh Báo Sớm (Chạy định kỳ mỗi 5 phút)"]
        Cron5([Cron: 0 */5 * * * ?]) --> ScanActive[Quét danh sách ví có status = ACTIVE]
        ScanActive --> CalcBurn[Tính Burn Rate hiện tại = Compute/h + Storage/h]
        CalcBurn --> CalcHours[Tính số giờ duy trì = Số dư / Burn Rate]
        CalcHours --> LessThan1h{Số giờ duy trì<br/><= 1.0 giờ?}
        
        LessThan1h -- Không --> Normal[Bình thường - Không cần can thiệp]
        LessThan1h -- Có --> CheckDebounce{Đã cảnh báo trong<br/>vòng 60 phút qua?}
        CheckDebounce -- Rồi --> SkipWarn[Bỏ qua - Tránh Spam người dùng]
        CheckDebounce -- Chưa --> SendAlert[CẬP NHẬT last_low_balance_warned_at<br/>1. Dispatch SSE: Event LOW_BALANCE_WARNING<br/>2. Gửi Email thông báo nguy cơ gián đoạn]
    end

    subgraph Auto_Cutoff ["Quy trình Tự Động Ngắt Máy Bảo Vệ Nợ (Khi Số Dư <= 0 VNĐ)"]
        DepletedTrigger([Kích hoạt: Số dư ví chạm <= 0 VNĐ]) --> LockWallet[Đổi trạng thái ví: user_wallet.walletStatus = 'SUSPENDED']
        LockWallet --> QueryRunningVMs[Lấy danh sách các VM đang RUNNING của User]
        QueryRunningVMs --> ShutdownLoop[Vòng lặp: Gọi VirtualMachineService.turnOff cho từng VM]
        ShutdownLoop --> StopBilling[Dừng ngay cước Compute của tất cả máy ảo]
        StopBilling --> RealtimeNotice[Bắn sự kiện Realtime SSE: WALLET_SUSPENDED]
        RealtimeNotice --> SendCutoffEmail[Gửi Email khẩn: Toàn bộ máy ảo đã tạm dừng do cạn ví]
        SendCutoffEmail --> RetentionGrace[Bảo lưu ổ đĩa Ceph trong 7 ngày chờ nạp tiền]
    end
```

---

## 3. CHI TIẾT KỸ THUẬT (TECHNICAL DETAILS)

---

### 3.1. Sơ đồ Thực thể Liên kết Cơ sở dữ liệu (Database ERD Diagram)
Sơ đồ ERD mô tả cấu trúc quan hệ toàn vẹn dữ liệu giữa các bảng trong phân hệ Billing và phân hệ Hạ tầng máy ảo:

```mermaid
erDiagram
    USERS ||--|| USER_WALLET : "sở hữu (1 - 1)"
    USER_WALLET ||--o{ WALLET_TRANSACTION : "lưu biến động số dư (1 - N)"
    USER_WALLET ||--o{ TOPUP_ORDER : "tạo đơn nạp VietQR (1 - N)"
    USERS ||--o{ VM_USAGE_SESSION : "phát sinh phiên chạy (1 - N)"
    VIRTUAL_MACHINE ||--o{ VM_USAGE_SESSION : "ghi nhận thời gian bật/tắt (1 - N)"
    USERS ||--o{ HOURLY_BILLING_RECORD : "quyết toán cước theo giờ (1 - N)"
    PRICING_HISTORY ||..o{ HOURLY_BILLING_RECORD : "tham chiếu đơn giá tính cước"

    USERS {
        string id PK "Định danh người dùng"
        string email "Email đăng nhập"
        string full_name "Họ và tên"
    }

    USER_WALLET {
        string id PK "Khóa chính UUID"
        string user_id UK "Tham chiếu USERS.id"
        decimal balance "Số dư khả dụng (VNĐ)"
        string currency "Loại tiền tệ (VND)"
        string wallet_status "ACTIVE, WARNING, SUSPENDED"
        datetime last_low_balance_warned_at "Thời điểm cảnh báo gần nhất"
        bigint version "Khóa phiên bản Optimistic Lock"
        datetime created_at "Ngày tạo"
        datetime updated_at "Ngày cập nhật"
    }

    WALLET_TRANSACTION {
        string id PK "Khóa chính UUID"
        string user_id "Tham chiếu USERS.id"
        string wallet_id "Tham chiếu USER_WALLET.id"
        decimal amount "Số tiền biến động (+/- VNĐ)"
        decimal balance_before "Số dư trước khi giao dịch"
        decimal balance_after "Số dư sau khi giao dịch"
        string transaction_type "TOPUP_PAYOS, HOURLY_USAGE_DEDUCTION"
        string reference_id "Mã tham chiếu (orderCode / HBR_id)"
        string description "Diễn giải chi tiết giao dịch"
        datetime created_at "Thời điểm giao dịch"
    }

    TOPUP_ORDER {
        string id PK "Khóa chính UUID"
        string user_id "Tham chiếu USERS.id"
        bigint order_code UK "Mã giao dịch PayOS 13 chữ số"
        decimal amount "Số tiền cần nạp (VNĐ)"
        string order_description "Nội dung chuyển khoản chứa mã memo"
        string checkout_url "Đường dẫn trang thanh toán PayOS"
        text qr_code "URL ảnh mã QR hoặc chuỗi EMVCo"
        string payment_link_id "Mã PaymentLink từ PayOS"
        string order_status "PENDING, SUCCESS, CANCELLED, EXPIRED"
        string counter_account_bank_id "Mã ngân hàng người chuyển"
        string counter_account_name "Tên chủ tài khoản người chuyển"
        string counter_account_number "Số tài khoản người chuyển"
        datetime paid_at "Thời điểm thanh toán thành công"
        datetime created_at "Ngày tạo đơn"
    }

    VIRTUAL_MACHINE {
        string id PK "Mã máy ảo VM"
        string created_user "ID người sở hữu"
        int vcpu "Số lượng vCPU"
        int ram "Dung lượng RAM (GB)"
        int root_disk "Dung lượng đĩa gốc (GB)"
        int status "Trạng thái: 1=RUNNING, 0=STOPPED, -1=DELETED"
    }

    VM_USAGE_SESSION {
        string id PK "Khóa chính UUID"
        string vm_id "Tham chiếu VIRTUAL_MACHINE.id"
        string user_id "Tham chiếu USERS.id"
        int vcpu "Số vCPU tại phiên chạy"
        int ram_gb "Dung lượng RAM tại phiên chạy"
        datetime started_at "Thời điểm VM bật (RUNNING)"
        datetime stopped_at "Thời điểm VM tắt (STOPPED)"
        bigint running_seconds "Tổng số giây chạy thực tế"
        datetime created_at "Ngày tạo"
    }

    HOURLY_BILLING_RECORD {
        string id PK "Khóa chính UUID"
        string user_id "Tham chiếu USERS.id"
        datetime billing_hour "Thời điểm chốt giờ quyết toán"
        decimal compute_amount "Cước Compute vCPU và RAM (VNĐ)"
        decimal storage_amount "Cước Storage Root và Volume (VNĐ)"
        decimal total_amount "Tổng cước của giờ (VNĐ)"
        bigint running_vm_seconds "Tổng số giây VM đã chạy trong giờ"
        bigint total_storage_gb "Tổng dung lượng đĩa tính cước (GB)"
        string billing_status "SUCCESS, INSUFFICIENT_FUNDS"
        datetime created_at "Thời điểm quyết toán"
    }

    PRICING_HISTORY {
        string id PK "Khóa chính UUID"
        decimal vcpu_price_hour "Đơn giá 1 vCPU / giờ (150 đ)"
        decimal ram_gb_price_hour "Đơn giá 1 GB RAM / giờ (100 đ)"
        decimal storage_gb_price_hour "Đơn giá 1 GB Storage / giờ (2 đ)"
        datetime effective_from "Thời điểm bắt đầu áp dụng"
        datetime effective_to "Thời điểm hết hiệu lực"
    }
```

---

### 3.2. Cấu trúc chi tiết các Bảng dữ liệu (Database Schema)

#### 1. Bảng `user_wallet` (Ví người dùng)
Quản lý trạng thái và số dư khả dụng của từng tài khoản.

| Cột (Column) | Kiểu dữ liệu | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | VARCHAR(36) | PRIMARY KEY | Khóa chính UUID sinh tự động |
| `user_id` | VARCHAR(36) | UNIQUE, NOT NULL | Khóa ngoại tham chiếu đến bảng `user` |
| `balance` | DECIMAL(18, 4) | NOT NULL, DEFAULT 0 | Số dư khả dụng hiện tại trong ví |
| `currency` | VARCHAR(10) | NOT NULL, DEFAULT 'VND' | Đơn vị tiền tệ lưu trữ |
| `wallet_status` | VARCHAR(20) | NOT NULL, DEFAULT 'ACTIVE' | Trạng thái: `ACTIVE`, `WARNING`, `SUSPENDED` |
| `last_low_balance_warned_at` | DATETIME | NULL | Mốc thời gian gửi cảnh báo $\le 1$ giờ gần nhất (để debounce) |
| `version` | BIGINT | NOT NULL, DEFAULT 0 | Khóa phiên bản phục vụ Optimistic Locking chống Race Condition |
| `created_at` | DATETIME | NOT NULL | Thời điểm khởi tạo ví |
| `updated_at` | DATETIME | NOT NULL | Thời điểm cập nhật số dư gần nhất |

#### 2. Bảng `wallet_transaction` (Sổ cái giao dịch bất biến - Immutable Ledger)
Tuân thủ nguyên tắc kế toán kép. Bản ghi một khi đã ghi vào bảng này sẽ **không bao giờ được phép sửa đổi hoặc xóa**.

| Cột (Column) | Kiểu dữ liệu | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | VARCHAR(36) | PRIMARY KEY | Khóa chính UUID |
| `user_id` | VARCHAR(36) | NOT NULL, INDEX | ID người dùng thực hiện giao dịch |
| `wallet_id` | VARCHAR(36) | NOT NULL, INDEX | Khóa ngoại tham chiếu `user_wallet.id` |
| `amount` | DECIMAL(18, 4) | NOT NULL | Số tiền biến động: Dương `+` (Nạp tiền), Âm `-` (Trừ cước) |
| `balance_before` | DECIMAL(18, 4) | NOT NULL | Số dư ví ngay trước thời điểm giao dịch |
| `balance_after` | DECIMAL(18, 4) | NOT NULL | Số dư ví ngay sau thời điểm giao dịch (`balance_before + amount`) |
| `transaction_type` | VARCHAR(50) | NOT NULL | Phân loại: `TOPUP_PAYOS`, `HOURLY_USAGE_DEDUCTION`, `MANUAL_ADJUST` |
| `reference_id` | VARCHAR(100) | INDEX | Mã tham chiếu nghiệp vụ (`orderCode` nạp tiền hoặc mã `HBR_...`) |
| `description` | VARCHAR(500) | NULL | Diễn giải minh bạch: "Nạp tiền ví...", "Cước Compute: 500 đ, Storage: 48 đ..." |
| `created_at` | DATETIME | NOT NULL | Thời điểm giao dịch phát sinh |

#### 3. Bảng `topup_order` (Đơn nạp tiền qua cổng PayOS)
Quản lý trạng thái vòng đời của các đơn yêu cầu nạp tiền VietQR.

| Cột (Column) | Kiểu dữ liệu | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | VARCHAR(36) | PRIMARY KEY | Khóa chính UUID |
| `user_id` | VARCHAR(36) | NOT NULL, INDEX | Người tạo yêu cầu nạp tiền |
| `order_code` | BIGINT | UNIQUE, NOT NULL | Mã đơn hàng độc bản gồm 13 chữ số gửi sang PayOS |
| `amount` | DECIMAL(18, 4) | NOT NULL | Số tiền yêu cầu nạp (tối thiểu 10.000 VNĐ) |
| `order_description` | VARCHAR(255) | NOT NULL | Nội dung chuyển khoản chứa mã Transfer Memo duy nhất |
| `checkout_url` | VARCHAR(1000) | NULL | Đường dẫn trang thanh toán Checkout trực tiếp trên PayOS |
| `qr_code` | TEXT | NULL | Đường dẫn ảnh mã VietQR hiển thị cho khách quét |
| `payment_link_id` | VARCHAR(100) | NULL | Mã liên kết thanh toán phía PayOS |
| `order_status` | VARCHAR(20) | NOT NULL, DEFAULT 'PENDING' | Trạng thái: `PENDING`, `SUCCESS`, `CANCELLED`, `EXPIRED` |
| `counter_account_bank_id` | VARCHAR(20) | NULL | Mã ngân hàng chuyển khoản của khách hàng |
| `counter_account_name` | VARCHAR(100) | NULL | Họ tên chủ tài khoản nguồn chuyển tiền |
| `counter_account_number` | VARCHAR(50) | NULL | Số tài khoản ngân hàng nguồn chuyển tiền |
| `paid_at` | DATETIME | NULL | Thời điểm giao dịch được khớp lệnh thành công |
| `created_at` | DATETIME | NOT NULL | Thời điểm tạo yêu cầu nạp tiền |

#### 4. Bảng `vm_usage_session` (Phiên sử dụng máy ảo theo giây)
Ghi nhận chính xác từng lần máy ảo được Bật (`RUNNING`) và Tắt (`STOPPED`).

| Cột (Column) | Kiểu dữ liệu | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | VARCHAR(36) | PRIMARY KEY | Khóa chính UUID |
| `vm_id` | VARCHAR(36) | NOT NULL, INDEX | Khóa ngoại tham chiếu máy ảo `virtual_machine.id` |
| `user_id` | VARCHAR(36) | NOT NULL, INDEX | Người sở hữu máy ảo |
| `vcpu` | INT | NOT NULL | Số lượng vCPU được cấu hình cho phiên chạy |
| `ram_gb` | INT | NOT NULL | Dung lượng RAM (GB) được cấu hình cho phiên chạy |
| `started_at` | DATETIME | NOT NULL | Mốc thời gian máy ảo chuyển trạng thái `RUNNING` |
| `stopped_at` | DATETIME | NULL | Mốc thời gian máy ảo tắt `STOPPED` (NULL nếu đang chạy) |
| `running_seconds` | BIGINT | NULL | Tổng số giây hoạt động thực tế của phiên |

#### 5. Bảng `hourly_billing_record` (Bảng kê quyết toán cước theo giờ)
Hóa đơn đo đếm định kỳ được hệ thống tự động chốt vào phút thứ 00 mỗi giờ.

| Cột (Column) | Kiểu dữ liệu | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | VARCHAR(36) | PRIMARY KEY | Khóa chính UUID |
| `user_id` | VARCHAR(36) | NOT NULL, INDEX | Người dùng chịu cước |
| `billing_hour` | DATETIME | NOT NULL, INDEX | Mốc thời gian kết thúc khung giờ (VD: `2026-09-21 23:00:00`) |
| `compute_amount` | DECIMAL(18, 4) | NOT NULL | Tiền tiêu thụ Compute (vCPU, RAM) trong giờ |
| `storage_amount` | DECIMAL(18, 4) | NOT NULL | Tiền lưu trữ Storage (Root Disk, Data Volumes) trong giờ |
| `total_amount` | DECIMAL(18, 4) | NOT NULL | Tổng cước của giờ (`compute_amount + storage_amount`) |
| `running_vm_seconds` | BIGINT | NOT NULL | Tổng thời gian chạy thực tế của tất cả máy ảo trong giờ |
| `total_storage_gb` | BIGINT | NOT NULL | Tổng dung lượng ổ đĩa tính phí trong giờ |
| `billing_status` | VARCHAR(20) | NOT NULL | Kết quả trừ tiền: `SUCCESS` hoặc `INSUFFICIENT_FUNDS` |

#### 6. Bảng `pricing_history` (Bảng giá đơn vị tham chiếu)
Định nghĩa đơn giá tài nguyên theo từng thời kỳ, cho phép điều chỉnh bảng giá mà không làm sai lệch cước quá khứ.

| Cột (Column) | Kiểu dữ liệu | Giá trị mặc định | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | VARCHAR(36) | UUID | Khóa chính |
| `vcpu_price_hour` | DECIMAL(18, 4) | `150.0000` | Giá 1 vCPU / giờ (150 VNĐ) |
| `ram_gb_price_hour` | DECIMAL(18, 4) | `100.0000` | Giá 1 GB RAM / giờ (100 VNĐ) |
| `storage_gb_price_hour` | DECIMAL(18, 4) | `2.0000` | Giá 1 GB Storage / giờ (2 VNĐ ~ 1.440 đ/GB/tháng) |
| `effective_from` | DATETIME | NOT NULL | Thời điểm bắt đầu có hiệu lực |
| `effective_to` | DATETIME | NULL | Thời điểm hết hiệu lực (NULL là hiện hành) |

---

### 3.3. Danh sách REST Endpoints & Payloads mẫu (API Specifications)

Toàn bộ các API được nhóm dưới tiền tố chuẩn: `/api/billing/v1`. Ngoại trừ Webhook mở public (xác thực qua chữ ký mật mã), tất cả các API khác đều yêu cầu Header:
```http
Authorization: Bearer <JWT_ACCESS_TOKEN>
```

---

#### 1. Lấy thông tin ví, Burn Rate và Thời gian duy trì còn lại
- **Route:** `GET /api/billing/v1/wallet`
- **Mục đích:** Cung cấp thông tin số dư ví, tốc độ đốt tiền tức thời theo giờ, số giờ còn lại và cờ cảnh báo số dư thấp cho giao diện Header/Dashboard.
- **Response mẫu (`200 OK`):**
```json
{
  "code": 200,
  "message": "Success",
  "data": {
    "userId": "usr_7a1b2c3d-4e5f-6a7b-8c9d-0e1f2a3b4c5d",
    "balance": 250000.0000,
    "currency": "VND",
    "walletStatus": "ACTIVE",
    "burnRatePerHour": 548.0000,
    "hoursRemaining": 456.2,
    "isLowBalance": false,
    "lastLowBalanceWarnedAt": null
  }
}
```

---

#### 2. Tạo đơn nạp tiền VietQR động
- **Route:** `POST /api/billing/v1/topup`
- **Request Body mẫu:**
```json
{
  "amount": 100000,
  "description": "Nap tien su dung may ao Cloud"
}
```
- **Response mẫu (`200 OK`):**
```json
{
  "code": 200,
  "message": "Success",
  "data": {
    "id": "topup_9b4e8271-fc34-4bc9-a803-128a1768fba0",
    "userId": "usr_7a1b2c3d-4e5f-6a7b-8c9d-0e1f2a3b4c5d",
    "orderCode": 1789664275385,
    "amount": 100000.0000,
    "orderDescription": "CSLUNEQ3NO0 NAP VI 9664275385",
    "checkoutUrl": "https://pay.payos.vn/web/8a856d88f86e4295828aa8558cbcf3b7",
    "qrCode": "https://img.vietqr.io/image/970422-0363586916-compact2.png?amount=100000&addInfo=CSLUNEQ3NO0+NAP+VI+9664275385&accountName=HOANG+VIET",
    "paymentLinkId": "8a856d88f86e4295828aa8558cbcf3b7",
    "orderStatus": "PENDING",
    "counterAccountBankId": null,
    "counterAccountName": null,
    "counterAccountNumber": null,
    "paidAt": null,
    "createdAt": "2026-09-21T22:15:30"
  }
}
```

---

#### 3. Kiểm tra trạng thái đơn nạp & Đồng bộ chủ động (Active Sync Polling)
- **Route:** `GET /api/billing/v1/topup/{orderCode}`
- **Mục đích:** Frontend gọi polling định kỳ mỗi 3 giây trong lúc Popup QR mở. Backend chủ động gọi sang PayOS kiểm tra trạng thái thanh toán và cập nhật tiền tức thì ngay cả khi chưa nhận Webhook.
- **Response mẫu (`200 OK`):**
```json
{
  "code": 200,
  "message": "Success",
  "data": {
    "id": "topup_9b4e8271-fc34-4bc9-a803-128a1768fba0",
    "orderCode": 1789664275385,
    "amount": 100000.0000,
    "orderStatus": "SUCCESS",
    "paidAt": "2026-09-21T22:16:15"
  }
}
```

---

#### 4. Khớp lệnh dự phòng khẩn cấp (Emergency Manual Confirm)
- **Route:** `POST /api/billing/v1/topup/{orderCode}/confirm`
- **Mục đích:** Nút "Tôi đã chuyển khoản thành công" trên giao diện khi khách hàng đã chuyển tiền nhưng mạng ngân hàng phản hồi chậm.
- **Response mẫu (`200 OK`):**
```json
{
  "code": 200,
  "message": "Khớp lệnh đơn nạp thành công",
  "data": {
    "orderCode": 1789664275385,
    "orderStatus": "SUCCESS",
    "paidAt": "2026-09-21T22:16:30"
  }
}
```

---

#### 5. Webhook tiếp nhận thanh toán từ PayOS
- **Route:** `POST /api/billing/v1/webhook/payos`
- **Quyền truy cập:** Public (Cấu hình `permitAll` trong `SecurityConfig`).
- **Bảo mật:** Xác thực chữ ký điện tử HMAC SHA-256 đối soát với `PAYOS_CHECKSUM_KEY`. Chống tấn công lặp gói (Replay Attack) và chống cộng tiền 2 lần (Idempotency).
- **Payload PayOS gửi đến mẫu:**
```json
{
  "code": "00",
  "desc": "success",
  "data": {
    "orderCode": 1789664275385,
    "amount": 100000,
    "description": "CSLUNEQ3NO0 NAP VI 9664275385",
    "accountNumber": "0363586916",
    "reference": "FT26264829103810",
    "transactionDateTime": "2026-09-21 22:15:30",
    "currency": "VND",
    "paymentLinkId": "8a856d88f86e4295828aa8558cbcf3b7",
    "code": "00",
    "desc": "Thanh toan thanh cong",
    "counterAccountBankId": "970422",
    "counterAccountName": "NGUYEN VAN A",
    "counterAccountNumber": "19038472910"
  },
  "signature": "d2f80c6575cb27e5a8f4df6782c5a96328329618ff7abecbb582bfae1bc1d84a"
}
```
- **Backend phản hồi cho PayOS (`200 OK`):**
```json
{
  "error": 0,
  "message": "Webhook processed successfully"
}
```

---

#### 6. Lấy lịch sử biến động số dư sổ cái (Transactions)
- **Route:** `GET /api/billing/v1/transactions?page=0&size=10`
- **Mục đích:** Bảng kê chi tiết từng dòng tiền ra/vào minh bạch cho người dùng.
- **Response mẫu (`200 OK`):**
```json
{
  "code": 200,
  "message": "Success",
  "data": {
    "content": [
      {
        "id": "tx_1a2b3c...",
        "amount": 100000.0000,
        "balanceBefore": 150000.0000,
        "balanceAfter": 250000.0000,
        "transactionType": "TOPUP_PAYOS",
        "referenceId": "1789664275385",
        "description": "Nạp tiền ví qua VietQR PayOS (Mã GD: 1789664275385)",
        "createdAt": "2026-09-21T22:16:15"
      },
      {
        "id": "tx_4d5e6f...",
        "amount": -548.0000,
        "balanceBefore": 150548.0000,
        "balanceAfter": 150000.0000,
        "transactionType": "HOURLY_USAGE_DEDUCTION",
        "referenceId": "HBR_usr_7a1b_2026-09-21T22:00",
        "description": "Cước Compute: 500 đ, Storage: 48 đ (Khung giờ 21:00 - 22:00 21/09/2026)",
        "createdAt": "2026-09-21T22:00:00"
      }
    ],
    "totalElements": 48,
    "totalPages": 5,
    "size": 10,
    "number": 0
  }
}
```

---

#### 7. Lấy lịch sử quyết toán cước theo giờ (Hourly Billing Records)
- **Route:** `GET /api/billing/v1/hourly-records?page=0&size=10`
- **Mục đích:** Báo cáo chi tiết từng giờ: số giây VM đã chạy, số GB ổ cứng, cước compute, cước storage.
- **Response mẫu (`200 OK`):**
```json
{
  "code": 200,
  "message": "Success",
  "data": {
    "content": [
      {
        "id": "hbr_8c9d0e...",
        "billingHour": "2026-09-21T22:00:00",
        "computeAmount": 500.0000,
        "storageAmount": 48.0000,
        "totalAmount": 548.0000,
        "runningVmSeconds": 3600,
        "totalStorageGb": 24,
        "billingStatus": "SUCCESS",
        "createdAt": "2026-09-21T22:00:01"
      }
    ],
    "totalElements": 24,
    "totalPages": 3,
    "size": 10,
    "number": 0
  }
}
```

---

### 3.4. Cấu hình Biến môi trường (Environment Variables)

Hệ thống tuân thủ nghiêm ngặt nguyên tắc bảo mật **Zero Hardcoded Secrets**. Không bao giờ commit các khóa bí mật vào kho mã nguồn. Toàn bộ mã khóa được nạp qua biến môi trường trong cấu hình `application-dev.yml` và `application-prod.yml`:

| Tên biến môi trường | Bắt buộc | Mô tả chi tiết | Mẫu giá trị |
| :--- | :---: | :--- | :--- |
| `PAYOS_CLIENT_ID` | Có | Client ID định danh kênh kết nối từ PayOS Dashboard | `4c508c89-f35a-4787-9854-d9866966f175` |
| `PAYOS_API_KEY` | Có | API Key dùng để ký các gói tin giao tiếp REST API PayOS | `72a8cc3e-2334-4a83-9c4e-854cb28a9d5d` |
| `PAYOS_CHECKSUM_KEY` | Có | Checksum Key tạo và xác thực chữ ký HMAC SHA-256 | `eeb5f582a801e5079631bf2a4c9822fb...` |
| `PAYOS_RETURN_URL` | Không | URL chuyển hướng Frontend khi thanh toán thành công | `http://localhost:3000/infra/billing/success` |
| `PAYOS_CANCEL_URL` | Không | URL chuyển hướng Frontend khi người dùng hủy đơn | `http://localhost:3000/infra/billing/cancel` |

Khai báo trong file `application-dev.yml`:
```yaml
app:
  fe-base-url: http://localhost:3000/infra
  payos:
    client-id: ${PAYOS_CLIENT_ID:}
    api-key: ${PAYOS_API_KEY:}
    checksum-key: ${PAYOS_CHECKSUM_KEY:}
    return-url: ${PAYOS_RETURN_URL:http://localhost:3000/infra/billing/success}
    cancel-url: ${PAYOS_CANCEL_URL:http://localhost:3000/infra/billing/cancel}
```

---

## 4. HƯỚNG DẪN THIẾT LẬP & KỊCH BẢN KIỂM THỬ (SETUP & TESTING)

---

### 4.1. Thiết lập tài khoản PayOS & Lấy mã khóa
1. Truy cập trang quản trị [https://payos.vn](https://payos.vn) và đăng ký tài khoản.
2. Tại mục **Liên kết ngân hàng**: Nhập số tài khoản ngân hàng của doanh nghiệp/cá nhân (MBBank, Vietcombank, Techcombank, VPBank, ACB...).
3. Tại mục **Kênh thanh toán (Payment Channels)**: Bấm tạo kênh thanh toán mới và sao chép bộ 3 khóa:
   - `Client ID`
   - `Api Key`
   - `Checksum Key`
4. Khai báo 3 biến môi trường vào máy chủ phát triển (PowerShell):
   ```powershell
   $env:PAYOS_CLIENT_ID="4c508c89-f35a-4787-9854-d9866966f175"
   $env:PAYOS_API_KEY="72a8cc3e-2334-4a83-9c4e-854cb28a9d5d"
   $env:PAYOS_CHECKSUM_KEY="eeb5f582a801e5079631bf2a4c9822fb..."
   ```

---

### 4.2. Cấu hình kiểm thử Webhook tại Localhost qua ngrok
Do server PayOS trên Internet không thể gửi HTTP POST trực tiếp đến `http://localhost:8080`, khi muốn kiểm thử webhook tự động tại máy cục bộ:

1. Chạy công cụ `ngrok` để tạo đường hầm Public URL:
   ```bash
   ngrok http 8080
   ```
   Ngrok sẽ cấp một địa chỉ Public dạng: `https://abcd-1234.ngrok-free.app`.

2. Cập nhật Webhook URL trên PayOS Dashboard:
   - Truy cập trang quản trị PayOS ➔ Cài đặt Webhook.
   - Nhập URL: `https://abcd-1234.ngrok-free.app/api/billing/v1/webhook/payos`.
   - Bấm **"Kiểm tra Webhook"** ➔ PayOS sẽ gửi thử một gói tin xác nhận phản hồi `{"error": 0}`.

> **Cơ chế Active Sync độc lập:** Ngay cả khi không bật `ngrok`, hệ thống vẫn tự động khớp tiền mượt mà nhờ cơ chế **Active Sync Polling** được kích hoạt tự động trên Modal nạp tiền!

---

### 4.3. Bảng kịch bản kiểm thử trọng yếu (Test Scenarios Matrix)

| Mã test | Tên kịch bản | Thao tác kiểm thử | Kết quả kỳ vọng |
| :---: | :--- | :--- | :--- |
| **TC-01** | **Nạp tiền quét mã VietQR thành công** | 1. Mở popup nạp tiền, chọn mệnh giá 50.000 đ.<br>2. Mở App ngân hàng thật quét mã QR.<br>3. Xác nhận chuyển khoản. | 1. App ngân hàng tự điền đúng STK, chủ TK và mã memo duy nhất.<br>2. Sau 1-3 giây chuyển khoản thành công, popup trên Web tự động đóng.<br>3. Thông báo "Nạp tiền thành công" xuất hiện, số dư ví tăng thêm đúng 50.000 đ.<br>4. Sổ cái lưu bản ghi `TOPUP_PAYOS`. |
| **TC-02** | **Chống cộng tiền trùng lặp (Idempotency)** | 1. Gửi Webhook thanh toán lần 1 qua Postman.<br>2. Gửi lại chính xác gói Webhook đó lần 2. | 1. Lần 1: Ví được cộng tiền thành công.<br>2. Lần 2: Hệ thống phát hiện đơn hàng đã `SUCCESS`, ghi log Idempotency OK và bỏ qua.<br>3. Số dư ví tuyệt đối không bị nhân đôi. |
| **TC-03** | **Đo đếm Compute theo giây (Per-second)** | 1. Bật máy ảo cấu hình 2 vCPU, 2GB RAM chạy trong 18 phút (1.080 giây) rồi bấm Tắt máy (`turnOff`).<br>2. Chờ Cron phút 00 quyết toán. | 1. Cước Compute tính chuẩn xác theo giây: `(2 * 150/3600 + 2 * 100/3600) * 1080 = 150 đ`.<br>2. Cước Storage đĩa 24GB vẫn tính đủ 1 giờ: `24 * 2 = 48 đ`.<br>3. Tổng trừ ví: `198 đ`. |
| **TC-04** | **Cảnh báo số dư duy trì $\le 1$ giờ** | 1. Duy trì số dư ví 500 đ, trong khi tổng Burn Rate các máy ảo là 780 đ/giờ ($500/780 \approx 0.64$ giờ $\le 1.0$).<br>2. Job quét 5 phút kích hoạt. | 1. Giao diện Web hiển thị Banner cảnh báo đỏ thời gian thực.<br>2. Hệ thống gửi email cảnh báo nguy cơ tắt máy ảo kèm thống kê Burn Rate cụ thể.<br>3. Debounce: Không gửi lặp lại trong 60 phút tiếp theo. |
| **TC-05** | **Tự động ngắt máy bảo vệ nợ (Cut-off)** | 1. Số dư ví sau khi trừ cước giờ chạm $\le 0$ VNĐ.<br>2. Scheduler kích hoạt `handleWalletDepletion`. | 1. Ví chuyển sang trạng thái `SUSPENDED`.<br>2. Toàn bộ VM đang chạy tự động chuyển sang trạng thái tắt (`STOPPED`/`INACTIVE`).<br>3. Nhận sự kiện SSE `WALLET_SUSPENDED` và Email thông báo ngừng dịch vụ.<br>4. Ổ cứng được bảo lưu 7 ngày chờ nạp tiền kích hoạt lại. |
| **TC-06** | **Chống xung đột đa luồng (Race Condition)** | 1. Kích hoạt đồng thời 5 request nạp tiền và trừ cước song song vào cùng một ví trong cùng mili-giây. | 1. Cơ chế khóa lạc quan `@Version` phát hiện va chạm phiên bản.<br>2. Spring `@Retryable` tự động nạp lại dữ liệu số dư mới nhất và thử lại.<br>3. Số dư cuối cùng khớp 100% tổng đại số các giao dịch, không bị lỗi Lost Update. |
