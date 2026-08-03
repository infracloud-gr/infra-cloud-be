# Kiến trúc Dữ liệu & Luồng hoạt động hệ thống

Tài liệu này giải thích các thực thể (Entity) cốt lõi trong cơ sở dữ liệu của Infra-Cloud và sơ đồ luồng hoạt động (Workflow) cho chức năng **Tạo Máy ảo (Virtual Machine)**.

---

## 1. Giải thích các Thực thể (Entities) cốt lõi

Cơ sở dữ liệu của hệ thống được thiết kế bao gồm các cụm thực thể chính như sau:

### Cụm Compute (Tính toán & Ảo hóa)
- **`Server`**: Đại diện cho các máy chủ vật lý (Host) chạy Hypervisor. Chứa thông tin về CPU, RAM, Disk tổng và phần tài nguyên đã được sử dụng.
- **`VirtualMachine`**: Đại diện cho Máy ảo (VM) được cấp phát cho người dùng. Liên kết chặt chẽ với `Server` (nằm trên host nào), `CloudImage` (hệ điều hành nào) và `Subnet` (nằm trong mạng nào).
- **`Flavor`**: Là các gói cấu hình (Template) có sẵn quy định số lượng vCPU, RAM, và Root Disk cho Máy ảo (Ví dụ: 2 vCPU, 4GB RAM, 50GB Disk).
- **`CloudImage`**: Quản lý các file ảnh hệ điều hành (Ubuntu, CentOS, Windows) dùng để boot VM.
- **`Snapshot`**: Bản sao lưu trạng thái và dữ liệu của máy ảo tại một thời điểm.

### Cụm Network (Mạng)
- **`Network` & `Subnet`**: Mạng ảo và dải mạng con (CIDR, Gateway). `Subnet` chứa thông tin cấp phát IP.
- **`Port`**: Cổng mạng ảo gắn vào thiết bị (VM hoặc Router). Mỗi Port giữ một địa chỉ IP và MAC duy nhất.
- **`Router` & `PortForwarding`**: Bộ định tuyến ảo để kết nối các mạng nội bộ (Internal) ra ngoài (External) hoặc thực hiện NAT port.
- **`Firewall` & `FirewallRule`**: Quản lý các nhóm luật bảo mật mạng (Security Group) chặn/mở port tcp/udp cho máy ảo.

### Cụm Storage (Lưu trữ)
- **`Volume`**: Các ổ cứng ảo (Block storage) bổ sung, có thể gắn (attach) hoặc tháo (detach) vào máy ảo.

### Cụm Quản trị & Hỗ trợ
- **`User`, `UserOtp`, `UserSession`**: Quản lý tài khoản, xác thực 2 bước (OTP), và phiên đăng nhập.
- **`Ticket` & `TicketComment`**: Hệ thống hỗ trợ khách hàng, nơi user gửi yêu cầu kỹ thuật và admin trả lời.
- **`ActivityLog`**: Log ghi nhận mọi thao tác (CRUD) của người dùng để audit.
- **`Metric`**: Bảng chứa số liệu thống kê (CPU, RAM usage) được ghi nhận định kỳ.

---

## 2. Luồng hoạt động (Workflow): Tạo Máy Ảo (Create Virtual Machine)

Khi người dùng gửi request tạo mới một Máy ảo (qua API `POST /api/virtual-machine/v1`), backend sẽ thực hiện một chuỗi các bước kiểm tra, cấp phát tài nguyên logic (DB) trước khi gửi sự kiện để thực thi tạo máy ảo vật lý (thông qua Libvirt/Agent).

Dưới đây là Sequence Diagram (Sơ đồ tuần tự) thể hiện quá trình này trong `VirtualMachineService.java`:

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant Controller as VirtualMachineController
    participant Service as VirtualMachineService
    participant DB as Database (Repositories)
    participant EventBus as Spring ApplicationContext
    participant Agent as VirtualMachineAgent (Worker)

    User->>Controller: Gửi Request Tạo VM (FlavorId, ImageId, SubnetId...)
    Controller->>Service: Gọi hàm create(req)
    
    %% Bước 1: Validate & Tìm Server
    Service->>DB: Truy xuất cấu hình Flavor (vCPU, RAM, Disk)
    DB-->>Service: Thông tin Flavor
    Service->>DB: Tìm Server vật lý phù hợp nhất (findBestComputeServer)
    DB-->>Service: Trả về Server (đủ RAM, CPU, Disk & Load hợp lý)
    
    %% Bước 2: Khởi tạo thông tin VM
    Service->>Service: Tạo Object VirtualMachine (Gán Password ngẫu nhiên nếu trống)
    
    %% Bước 3: Setup Network & Cấp phát IP
    Service->>DB: Lấy thông tin Subnet & Network
    DB-->>Service: Subnet, Network details
    Service->>Service: Tạo Port mạng mới cho VM (Gắn IP tĩnh từ Subnet)
    Service->>DB: Lưu Port vào DB
    
    %% Bước 4: Setup OS & Router nội bộ
    Service->>DB: Tìm đường dẫn CloudImage (OS)
    DB-->>Service: Trả về Image details
    Service->>Service: Khởi tạo Router nội bộ (Internal Router) & Port cho Router
    Service->>DB: Lưu VirtualMachine status = CREATING
    
    %% Bước 5: Bắn Event tạo thực tế
    Service->>EventBus: Publish sự kiện VmCreationEvent (chứa IP, MAC, OS, RAM...)
    EventBus-->>Agent: Bắt sự kiện tạo VM
    
    Controller-->>User: Trả về 200 OK (Đang khởi tạo)
    
    %% Bước 6: Worker chạy ngầm
    Note over Agent: Agent chạy ngầm giao tiếp với QEMU/Libvirt<br/>trên Compute Server để spawn VM
    Agent->>DB: (Sau khi hoàn tất) Cập nhật trạng thái VM thành ACTIVE
```

### Các logic cốt lõi trong quá trình này:
1. **Thuật toán cấp phát Server (`findBestComputeServer`)**: Không phải tạo máy ảo ở bất kỳ đâu, hệ thống sẽ lọc các Host có `Status = ACTIVE` và kiểm tra dung lượng `RamRemaining`, `CpuRemaining` cũng như % quá tải không vượt quá ngưỡng `RebalanceConfig` cho phép.
2. **Cơ chế Event-Driven**: Việc tạo máy ảo vật lý mất nhiều thời gian (clone ổ cứng, setup mạng), do đó `VirtualMachineService` chỉ lưu thông tin vào DB với trạng thái `CREATING` và bắn `VmCreationEvent` ra Message Queue (hoặc ApplicationEventPublisher). Controller sẽ trả về ngay cho Client mà không bắt người dùng phải chờ. Mọi công việc nặng nhọc được giao cho `VirtualMachineAgent` thực thi bất đồng bộ.
