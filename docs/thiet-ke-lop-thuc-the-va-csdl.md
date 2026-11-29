### 3.3.2. Thiết kế lớp thực thể và cơ sở dữ liệu theo từng phân hệ (Domain)

Hệ thống quản lý hạ tầng đám mây **Infra-Cloud** được xây dựng theo kiến trúc **Monolith (nguyên khối)** sử dụng chung một cơ sở dữ liệu quan hệ **MySQL**. Để thuận tiện cho việc phân tích, thiết kế và theo dõi cấu trúc dữ liệu, toàn bộ 27 lớp thực thể (entity) của hệ thống được tổ chức và gom nhóm theo **6 phân hệ nghiệp vụ (Domain)** độc lập về mặt logic:

1. **Phân hệ Người dùng & Xác thực (Identity & Access Domain)**
2. **Phân hệ Hạ tầng Điện toán & Lưu trữ (Compute & Storage Domain)**
3. **Phân hệ Mạng ảo & Tường lửa (Networking & Security Domain)**
4. **Phân hệ Ví điện tử & Tính cước (Wallet & Billing Domain)**
5. **Phân hệ Hỗ trợ & Trò chuyện (Support & Chat Domain)**
6. **Phân hệ Giám sát, Nhật ký & Cấu hình hệ thống (Observability & System Domain)**

> **Ghi chú chung:** Ngoại trừ thực thể `Metric` (sử dụng khóa chính tự tăng `Long id`), tất cả các lớp thực thể còn lại trong hệ thống đều kế thừa lớp cơ sở trừu tượng `BaseEntity` chứa các trường kiểm toán dùng chung: `id` (UUID `varchar(36)`), `createdUser` (`created_user`), `createdAt` (`created_at`), `modifiedBy` (`modified_by`), `modifiedAt` (`modified_at`) và `status` (`int`). Trong các biểu đồ dưới đây, `id`, `status` và các mốc thời gian chính được thể hiện rõ để đảm bảo tính trực quan.

---

#### a) Biểu đồ lớp thực thể và cơ sở dữ liệu của phân hệ Người dùng & Xác thực (Identity & Access)

Phân hệ này đảm nhiệm quản lý thông tin tài khoản, phân quyền theo vai trò (`roleType`: Admin/User), quản lý phiên đăng nhập JWT và xác thực OTP khi khôi phục mật khẩu.

Xác định được **3 đối tượng** cần quản lý:
- **Người dùng** => Lớp `User`: mã định danh, địa chỉ email, mật khẩu mã hóa, họ tên đầy đủ, số điện thoại, ảnh đại diện, loại vai trò, địa chỉ, trạng thái tài khoản.
- **Phiên đăng nhập** => Lớp `UserSession`: mã định danh, mã người dùng, thời điểm đăng nhập, mã định danh refresh token (`refreshJti`), mã định danh access token (`accessJti`), trạng thái thu hồi (`revoked`), địa chỉ IP truy cập, trình duyệt/thiết bị (`userAgent`), trạng thái.
- **Mã xác thực OTP** => Lớp `UserOtp`: mã định danh, mã người dùng, mã OTP, thời gian hết hạn, trạng thái.

*Quan hệ giữa các lớp thực thể:*
- Một người dùng có thể có nhiều phiên đăng nhập, một phiên đăng nhập thuộc về một người dùng => `User` – `UserSession` (**1-n**).
- Một người dùng có thể tạo nhiều mã OTP, một mã OTP thuộc về một người dùng => `User` – `UserOtp` (**1-n**).

```mermaid
classDiagram
    class User {
        -id : String
        -email : String
        -password : String
        -fullName : String
        -phone : String
        -avatar : String
        -roleType : Integer
        -address : String
        -status : int
        -createdAt : LocalDateTime
    }

    class UserSession {
        -id : String
        -userId : String
        -loggedInAt : LocalDateTime
        -refreshJti : String
        -accessJti : String
        -revoked : Boolean
        -remoteIp : String
        -userAgent : String
        -status : int
    }

    class UserOtp {
        -id : String
        -userId : String
        -otp : String
        -expiredAt : LocalDateTime
        -status : int
    }

    User "1" *-- "0..*" UserSession
    User "1" *-- "0..*" UserOtp
```

*Hình 3.6. Biểu đồ lớp thực thể cho phân hệ Người dùng & Xác thực*

```mermaid
erDiagram
    user {
        varchar(36) id PK
        varchar(255) email UK
        varchar(255) password
        varchar(255) full_name
        varchar(20) phone
        varchar(255) avatar
        int role_type
        varchar(255) address
        int status
        timestamp created_at
    }

    user_session {
        varchar(36) id PK
        varchar(36) user_id FK
        timestamp logged_in_at
        varchar(255) refresh_jti UK
        varchar(255) access_jti
        boolean revoked
        varchar(255) remote_ip
        varchar(255) user_agent
        int status
    }

    user_otp {
        varchar(36) id PK
        varchar(36) user_id FK
        varchar(255) otp
        timestamp expired_at
        int status
    }

    user ||--o{ user_session : "có"
    user ||--o{ user_otp : "tạo"
```

*Hình 3.7. Biểu đồ cơ sở dữ liệu cho phân hệ Người dùng & Xác thực*

---

#### b) Biểu đồ lớp thực thể và cơ sở dữ liệu của phân hệ Hạ tầng Điện toán & Lưu trữ (Compute & Storage)

Phân hệ cốt lõi của hệ thống IaaS, quản lý cụm máy chủ vật lý, danh mục cấu hình (Flavor), ảnh hệ điều hành (Cloud Image), khóa SSH và toàn bộ vòng đời máy ảo (VM), ổ đĩa lưu trữ khối (Volume - Ceph RBD) và bản sao lưu (Snapshot).

Xác định được **7 đối tượng** cần quản lý:
- **Máy chủ vật lý** => Lớp `Server`: địa chỉ IP công khai, IP nội bộ, tên máy chủ, tài khoản/khóa SSH quản trị, tổng CPU/RAM/Disk, tài nguyên đang giữ chỗ (`holding*`) và đã sử dụng (`used*`), tỷ lệ sử dụng CPU/RAM/Disk, loại máy chủ (Compute/Router/Storage), tên miền.
- **Gói cấu hình máy ảo** => Lớp `Flavor`: tên gói cấu hình, số nhân vCPU, dung lượng RAM, dung lượng ổ đĩa gốc (`rootDisk`), loại hình tính cước (`billingType`), đơn giá (`price`).
- **Ảnh hệ điều hành** => Lớp `CloudImage`: tên ảnh, phiên bản, loại hệ điều hành (`os`), mô tả, đường dẫn tải (`downloadUrl`), biến thể (`variant`), mẫu cấu hình (`template`).
- **Khóa SSH** => Lớp `SSHKey`: tên khóa, khóa bí mật (`privateKey`), khóa công khai (`publicKey`).
- **Máy ảo** => Lớp `VirtualMachine`: tên máy ảo, mã định danh nội bộ (`code`), tham chiếu `flavorId`, `serverId`, `prevServerId`, `cloudImageId`, `subnetId`, `portId`, `firewallId`, `volumeId`, `sshId`, `snapshotId`, thông số CPU/RAM/RootDisk, địa chỉ IP, mật khẩu, loại tính cước.
- **Ổ đĩa lưu trữ** => Lớp `Volume`: tên ổ đĩa, mô tả, dung lượng GB (`sizeGB`), mã máy ảo đang gắn (`virtualMachineId`), loại ổ đĩa (`type`: Root/Data).
- **Bản sao lưu** => Lớp `Snapshot`: tên bản sao lưu, mô tả, mã máy ảo (`vmId`), kích thước (`size`).

*Quan hệ giữa các lớp thực thể:*
- Một máy chủ vật lý chứa nhiều máy ảo, mỗi máy ảo chạy trên một máy chủ vật lý => `Server` – `VirtualMachine` (**1-n**).
- Một gói cấu hình (`Flavor`) được áp dụng cho nhiều máy ảo => `Flavor` – `VirtualMachine` (**1-n**).
- Một ảnh hệ điều hành (`CloudImage`) được dùng để khởi tạo nhiều máy ảo => `CloudImage` – `VirtualMachine` (**1-n**).
- Một khóa SSH (`SSHKey`) có thể gắn cho nhiều máy ảo => `SSHKey` – `VirtualMachine` (**1-n**).
- Một máy ảo có thể gắn nhiều ổ đĩa (`Volume`) => `VirtualMachine` – `Volume` (**1-n**).
- Một máy ảo có thể có nhiều bản sao lưu (`Snapshot`) => `VirtualMachine` – `Snapshot` (**1-n**).

```mermaid
classDiagram
    class Server {
        -id : String
        -name : String
        -ip : String
        -privateIp : String
        -cpu : Integer
        -ram : Float
        -rootDisk : Float
        -usedCpu : Integer
        -usedRam : Float
        -usedDisk : Float
        -holdingCpu : Integer
        -holdingRam : Float
        -holdingDisk : Float
        -type : Integer
        -status : int
    }

    class Flavor {
        -id : String
        -name : String
        -vcpu : Integer
        -ram : Integer
        -rootDisk : Integer
        -billingType : int
        -price : BigDecimal
        -status : int
    }

    class CloudImage {
        -id : String
        -name : String
        -version : String
        -os : Integer
        -description : String
        -downloadUrl : String
        -variant : String
        -template : String
        -status : int
    }

    class SSHKey {
        -id : String
        -name : String
        -privateKey : String
        -publicKey : String
        -status : int
    }

    class VirtualMachine {
        -id : String
        -name : String
        -code : String
        -flavorId : String
        -serverId : String
        -prevServerId : String
        -cloudImageId : String
        -subnetId : String
        -ip : String
        -portId : String
        -firewallId : String
        -volumeId : String
        -sshId : String
        -snapshotId : String
        -vcpu : Integer
        -ram : Integer
        -rootDisk : Integer
        -billingType : Integer
        -status : int
    }

    class Volume {
        -id : String
        -name : String
        -description : String
        -sizeGB : Integer
        -virtualMachineId : String
        -type : Integer
        -status : int
    }

    class Snapshot {
        -id : String
        -name : String
        -description : String
        -vmId : String
        -size : int
        -status : int
    }

    Server "1" --> "0..*" VirtualMachine
    Flavor "1" --> "0..*" VirtualMachine
    CloudImage "1" --> "0..*" VirtualMachine
    SSHKey "1" --> "0..*" VirtualMachine
    VirtualMachine "1" *-- "0..*" Volume
    VirtualMachine "1" *-- "0..*" Snapshot
```

*Hình 3.8. Biểu đồ lớp thực thể cho phân hệ Hạ tầng Điện toán & Lưu trữ*

```mermaid
erDiagram
    server {
        varchar(36) id PK
        varchar(255) ip UK
        varchar(255) private_ip
        varchar(255) name
        int cpu
        float ram
        float root_disk
        int used_cpu
        float used_ram
        float used_disk
        int holding_cpu
        float holding_ram
        float holding_disk
        int type
        double cpu_usage_percent
        double ram_usage_percent
        double disk_usage_percent
        int status
    }

    flavor {
        varchar(36) id PK
        varchar(255) name
        int vcpu
        int ram
        int root_disk
        int billing_type
        decimal price
        int status
    }

    cloud_image {
        varchar(36) id PK
        varchar(255) name UK
        varchar(255) version
        int os
        varchar(255) description
        varchar(255) download_url
        varchar(255) variant
        varchar(255) template
        int status
    }

    ssh_key {
        varchar(36) id PK
        varchar(255) name
        text private_key
        text public_key
        int status
    }

    virtual_machine {
        varchar(36) id PK
        varchar(255) name
        varchar(255) code
        varchar(36) server_id FK
        varchar(36) prev_server_id
        varchar(36) flavor_id FK
        varchar(36) cloud_image_id FK
        varchar(36) ssh_id FK
        varchar(36) subnet_id FK
        varchar(36) firewall_id FK
        varchar(36) volume_id
        varchar(36) port_id
        varchar(36) snapshot_id
        varchar(50) ip
        int vcpu
        int ram
        int root_disk
        int billing_type
        int status
    }

    volume {
        varchar(36) id PK
        varchar(255) name
        varchar(255) description
        int size_gb
        varchar(36) virtual_machine_id FK
        int type
        int status
    }

    snapshot {
        varchar(36) id PK
        varchar(255) name
        varchar(255) description
        varchar(36) vm_id FK
        int size
        int status
    }

    server ||--o{ virtual_machine : "chạy"
    flavor ||--o{ virtual_machine : "cấu hình"
    cloud_image ||--o{ virtual_machine : "cài đặt"
    ssh_key ||--o{ virtual_machine : "gắn"
    virtual_machine ||--o{ volume : "sở hữu"
    virtual_machine ||--o{ snapshot : "sao lưu"
```

*Hình 3.9. Biểu đồ cơ sở dữ liệu cho phân hệ Hạ tầng Điện toán & Lưu trữ*

---

#### c) Biểu đồ lớp thực thể và cơ sở dữ liệu của phân hệ Mạng ảo & Tường lửa (Networking & Security)

Phân hệ này mô hình hóa mạng định nghĩa bằng phần mềm (SDN) trên nền tảng Open vSwitch/VXLAN, quản lý phân hoạch IP, định tuyến NAT, chuyển tiếp cổng và tường lửa bảo vệ máy ảo.

Xác định được **8 đối tượng** cần quản lý:
- **Mạng ảo** => Lớp `Network`: tên mạng, mã mạng (`code`), mã hầm VXLAN (`vxlanId`), cờ bật NAT (`isEnableNat`).
- **Mạng con** => Lớp `Subnet`: tên mạng con, mã mạng ảo (`networkId`), dải địa chỉ `cidr`, địa chỉ `gatewayIp`, dải cấp phát IP (`startIp`, `endIp`), danh sách DNS (`dnsNameServers`).
- **Bộ định tuyến ảo** => Lớp `Router`: tên router, loại router (`type`), mã mạng ảo (`networkId`).
- **Cổng mạng** => Lớp `Port`: tên giao diện mạng (`iface`), mã mạng con (`subnetId`), mã thiết bị gắn (`deviceId`), loại thiết bị (`deviceType`: VM/Router), địa chỉ MAC (`macAddress`), địa chỉ IP (`ip`), loại cổng (`portType`).
- **Chuyển tiếp cổng** => Lớp `PortForwarding`: tên luật, mã máy ảo (`vmId`), cổng máy ảo (`vmPort`), cổng máy chủ (`serverPort`), mã máy chủ compute (`computeServerId`), mã router (`routerId`, `externalRouterId`, `routerPortId`), cờ HTTP (`isHttp`), tiền tố tên miền (`prefixDomain`).
- **Tường lửa** => Lớp `Firewall`: tên bộ tường lửa, mô tả.
- **Quy tắc tường lửa** => Lớp `FirewallRule`: mã tường lửa (`firewallId`), giao thức (`protocol`), dải cổng (`portRange`), IP nguồn (`sourceIp`), IP đích (`destinationIp`), độ ưu tiên (`priority`), mô tả, hành động (`action`: ALLOW/DENY).
- **Áp dụng tường lửa** => Lớp `FirewallApplyRule`: mã tường lửa (`firewallId`), mã máy ảo (`vmId`).

*Quan hệ giữa các lớp thực thể:*
- Một mạng ảo (`Network`) chứa nhiều mạng con (`Subnet`) => `Network` – `Subnet` (**1-n**).
- Một mạng ảo (`Network`) chỉ có duy nhất một bộ định tuyến nội bộ (`Router`) => `Network` – `Router` (**1-1**).
- Một mạng con (`Subnet`) cấp phát nhiều cổng mạng (`Port`) cho máy ảo hoặc bộ định tuyến => `Subnet` – `Port` (**1-n**).
- Một bộ định tuyến (`Router`) gắn nhiều cổng mạng (`Port`) thông qua `(deviceId, deviceType = ROUTER)` => `Router` – `Port` (**1-n**).
- Một bộ định tuyến (`Router`) và một cổng chuyển tiếp (`Port` qua `routerPortId`) phục vụ nhiều luật chuyển tiếp cổng (`PortForwarding`) => `Router` – `PortForwarding` (**1-n**), `Port` – `PortForwarding` (**1-n**).
- Một tường lửa (`Firewall`) bao gồm nhiều quy tắc lọc (`FirewallRule`) => `Firewall` – `FirewallRule` (**1-n**).
- Một tường lửa (`Firewall`) có thể áp dụng cho nhiều máy ảo thông qua bảng ánh xạ `FirewallApplyRule` => `Firewall` – `FirewallApplyRule` (**1-n**).

```mermaid
classDiagram
    class Network {
        -id : String
        -name : String
        -code : String
        -vxlanId : Integer
        -isEnableNat : Integer
        -status : int
    }

    class Subnet {
        -id : String
        -name : String
        -networkId : String
        -cidr : String
        -gatewayIp : String
        -startIp : String
        -endIp : String
        -dnsNameServers : String
        -status : int
    }

    class Router {
        -id : String
        -name : String
        -type : Integer
        -networkId : String
        -status : int
    }

    class Port {
        -id : String
        -iface : String
        -subnetId : String
        -deviceId : String
        -deviceType : Integer
        -macAddress : String
        -ip : String
        -portType : Integer
        -status : int
    }

    class PortForwarding {
        -id : String
        -name : String
        -vmId : String
        -vmPort : int
        -serverPort : int
        -computeServerId : String
        -routerId : String
        -routerPortId : String
        -externalRouterId : String
        -isHttp : Boolean
        -prefixDomain : String
        -status : int
    }

    class Firewall {
        -id : String
        -name : String
        -description : String
        -status : int
    }

    class FirewallRule {
        -id : String
        -firewallId : String
        -protocol : Integer
        -portRange : String
        -sourceIp : String
        -destinationIp : String
        -priority : Integer
        -action : String
        -description : String
        -status : int
    }

    class FirewallApplyRule {
        -id : String
        -firewallId : String
        -vmId : String
        -status : int
    }

    Network "1" *-- "0..*" Subnet
    Network "1" *-- "0..1" Router
    Subnet "1" *-- "0..*" Port
    Router "1" *-- "0..*" Port
    Router "1" *-- "0..*" PortForwarding
    Port "1" --> "0..*" PortForwarding
    Firewall "1" *-- "0..*" FirewallRule
    Firewall "1" *-- "0..*" FirewallApplyRule
```

*Hình 3.10. Biểu đồ lớp thực thể cho phân hệ Mạng ảo & Tường lửa*

```mermaid
erDiagram
    network {
        varchar(36) id PK
        varchar(255) name
        varchar(255) code
        int vxlan_id
        int is_enable_nat
        int status
    }

    subnet {
        varchar(36) id PK
        varchar(255) name
        varchar(36) network_id FK
        varchar(50) cidr
        varchar(50) gateway_ip
        varchar(50) start_ip
        varchar(50) end_ip
        varchar(255) dns_name_servers
        int status
    }

    router {
        varchar(36) id PK
        varchar(255) name
        int type
        varchar(36) network_id FK
        int status
    }

    port {
        varchar(36) id PK
        varchar(255) iface UK
        varchar(36) subnet_id FK
        varchar(36) device_id
        int device_type
        varchar(50) mac_address UK
        varchar(50) ip
        int port_type
        int status
    }

    port_forwarding {
        varchar(36) id PK
        varchar(255) name
        varchar(36) vm_id FK
        int vm_port
        int server_port
        varchar(36) compute_server_id
        varchar(36) router_id FK
        varchar(36) router_port_id FK
        varchar(36) external_router_id
        boolean is_http
        varchar(255) prefix_domain
        int status
    }

    firewall {
        varchar(36) id PK
        varchar(255) name
        varchar(255) description
        int status
    }

    firewall_rule {
        varchar(36) id PK
        varchar(36) firewall_id FK
        int protocol
        varchar(50) port_range
        varchar(50) source_ip
        varchar(50) destination_ip
        int priority
        varchar(50) action
        varchar(255) description
        int status
    }

    firewall_apply_rule {
        varchar(36) id PK
        varchar(36) firewall_id FK
        varchar(36) vm_id FK
        int status
    }

    network ||--o{ subnet : "chứa"
    network ||--o| router : "định tuyến"
    subnet ||--o{ port : "cấp phát"
    router ||--o{ port : "gắn cổng"
    router ||--o{ port_forwarding : "định tuyến"
    port ||--o{ port_forwarding : "cổng chuyển tiếp"
    firewall ||--o{ firewall_rule : "gồm"
    firewall ||--o{ firewall_apply_rule : "áp dụng"
```

*Hình 3.11. Biểu đồ cơ sở dữ liệu cho phân hệ Mạng ảo & Tường lửa*

---

#### d) Biểu đồ lớp thực thể và cơ sở dữ liệu của phân hệ Ví điện tử & Tính cước (Wallet & Billing)

Phân hệ này quản lý số dư ví trả trước, tích hợp nạp tiền qua cổng thanh toán PayOS (VietQR), theo dõi các phiên chạy máy ảo (`VmUsageSession`) và tự động chốt cước định kỳ theo phút, giờ và tháng.

Xác định được **8 đối tượng** cần quản lý:
- **Ví người dùng** => Lớp `UserWallet`: mã người dùng (`userId`), số dư (`balance`), đơn vị tiền tệ (`currency`), trạng thái ví (`walletStatus`), thời điểm cảnh báo số dư thấp gần nhất (`lastLowBalanceWarnedAt`).
- **Đơn nạp tiền** => Lớp `TopupOrder`: mã đơn hàng (`orderCode`), mã người dùng (`userId`), số tiền nạp (`amount`), trạng thái đơn (`orderStatus`), đường dẫn thanh toán (`checkoutUrl`), mã QR (`qrCode`), thông tin đối soát ngân hàng từ PayOS (`counterAccount*`, `paymentLinkId`, `paidAt`).
- **Giao dịch ví** => Lớp `WalletTransaction`: mã người dùng (`userId`), số tiền biến động (`amount`), số dư trước/sau (`balanceBefore`, `balanceAfter`), loại giao dịch (`type`), mã tham chiếu (`referenceId`), mô tả.
- **Lịch sử đơn giá** => Lớp `PricingHistory`: đơn giá theo giờ cho vCPU (`vcpuPriceHour`), RAM (`ramGbPriceHour`), ổ đĩa (`storageGbPriceHour`), hiệu lực từ/đến (`effectiveFrom`, `effectiveTo`), tỷ lệ (`rate`).
- **Phiên sử dụng máy ảo** => Lớp `VmUsageSession`: mã máy ảo (`vmId`), mã người dùng (`userId`), mã máy chủ (`serverId`), thông số chụp thời điểm chạy (`vcpu`, `ramGb`, `rootDiskGb`, `price`, `billingType`), thời gian bắt đầu/kết thúc (`startedAt`, `stoppedAt`, `durationSeconds`), trạng thái phiên (`sessionStatus`), cờ kết thúc/trừ cước cuối (`isFinal`, `isLastCharge`).
- **Bản ghi tính cước theo phút / giờ / tháng** => Các lớp `MinuteBillingRecord`, `HourlyBillingRecord`, `MonthlyBillingRecord`: mã người dùng (`userId`), mốc thời gian tính cước (`billingMinute` / `billingHour` / `billingMonth`), chi phí điện toán (`computeAmount`), chi phí lưu trữ (`storageAmount`), tổng chi phí (`totalAmount`), tổng giây VM chạy (`runningVmSeconds`), tổng dung lượng lưu trữ (`totalStorageGb`), số lượng VM (`vmCount`), trạng thái thanh toán (`billingStatus`).

*Quan hệ giữa các lớp thực thể:*
- Một người dùng có duy nhất một ví điện tử => `User` – `UserWallet` (**1-1**).
- Một ví người dùng phát sinh nhiều đơn nạp tiền (`TopupOrder`) và nhiều giao dịch ví (`WalletTransaction`) => `UserWallet` – `TopupOrder` (**1-n**), `UserWallet` – `WalletTransaction` (**1-n**).
- Một ví/người dùng có nhiều phiên sử dụng máy ảo (`VmUsageSession`) và nhiều bản ghi chốt cước theo phút/giờ/tháng (`MinuteBillingRecord`, `HourlyBillingRecord`, `MonthlyBillingRecord`) => quan hệ **1-n**.
- `PricingHistory` lưu bảng giá áp dụng theo khoảng thời gian cho hệ thống tính cước.

```mermaid
classDiagram
    class UserWallet {
        -id : String
        -userId : String
        -balance : BigDecimal
        -currency : String
        -walletStatus : String
        -lastLowBalanceWarnedAt : LocalDateTime
        -status : int
    }

    class TopupOrder {
        -id : String
        -orderCode : Long
        -userId : String
        -amount : BigDecimal
        -orderStatus : String
        -checkoutUrl : String
        -qrCode : String
        -paymentLinkId : String
        -paidAt : LocalDateTime
        -status : int
    }

    class WalletTransaction {
        -id : String
        -userId : String
        -amount : BigDecimal
        -balanceBefore : BigDecimal
        -balanceAfter : BigDecimal
        -type : int
        -referenceId : String
        -description : String
        -status : int
    }

    class VmUsageSession {
        -id : String
        -vmId : String
        -userId : String
        -serverId : String
        -vcpu : Integer
        -ramGb : Integer
        -rootDiskGb : Integer
        -price : BigDecimal
        -billingType : Integer
        -startedAt : LocalDateTime
        -stoppedAt : LocalDateTime
        -durationSeconds : Long
        -sessionStatus : String
        -isFinal : Boolean
        -isLastCharge : Boolean
    }

    class HourlyBillingRecord {
        -id : String
        -userId : String
        -billingHour : LocalDateTime
        -computeAmount : BigDecimal
        -storageAmount : BigDecimal
        -totalAmount : BigDecimal
        -runningVmSeconds : Long
        -totalStorageGb : Long
        -vmCount : Integer
        -billingStatus : String
    }

    class MinuteBillingRecord {
        -id : String
        -userId : String
        -billingMinute : LocalDateTime
        -computeAmount : BigDecimal
        -storageAmount : BigDecimal
        -totalAmount : BigDecimal
        -runningVmSeconds : Long
        -totalStorageGb : Long
        -vmCount : Integer
        -billingStatus : String
    }

    class MonthlyBillingRecord {
        -id : String
        -userId : String
        -billingMonth : LocalDateTime
        -computeAmount : BigDecimal
        -storageAmount : BigDecimal
        -totalAmount : BigDecimal
        -runningVmSeconds : Long
        -totalStorageGb : Long
        -vmCount : Integer
        -billingStatus : String
    }

    class PricingHistory {
        -id : String
        -vcpuPriceHour : BigDecimal
        -ramGbPriceHour : BigDecimal
        -storageGbPriceHour : BigDecimal
        -effectiveFrom : LocalDateTime
        -effectiveTo : LocalDateTime
        -rate : Double
        -status : int
    }

    UserWallet "1" --> "0..*" TopupOrder
    UserWallet "1" --> "0..*" WalletTransaction
    UserWallet "1" --> "0..*" VmUsageSession
    UserWallet "1" --> "0..*" MinuteBillingRecord
    UserWallet "1" --> "0..*" HourlyBillingRecord
    UserWallet "1" --> "0..*" MonthlyBillingRecord
```

*Hình 3.12. Biểu đồ lớp thực thể cho phân hệ Ví điện tử & Tính cước*

```mermaid
erDiagram
    user_wallet {
        varchar(36) id PK
        varchar(36) user_id UK
        decimal balance
        varchar(10) currency
        varchar(30) wallet_status
        timestamp last_low_balance_warned_at
        int status
    }

    topup_order {
        varchar(36) id PK
        bigint order_code UK
        varchar(36) user_id FK
        decimal amount
        varchar(30) order_status
        varchar(1000) checkout_url
        varchar(1000) qr_code
        varchar(50) counter_account_bank_id
        varchar(100) counter_account_name
        varchar(50) counter_account_number
        varchar(100) payment_link_id
        timestamp paid_at
        int status
    }

    wallet_transaction {
        varchar(36) id PK
        varchar(36) user_id FK
        decimal amount
        decimal balance_before
        decimal balance_after
        int type
        varchar(100) reference_id
        varchar(500) description
        int status
    }

    vm_usage_session {
        varchar(36) id PK
        varchar(36) vm_id FK
        varchar(36) user_id FK
        varchar(36) server_id FK
        int vcpu
        int ram_gb
        int root_disk_gb
        decimal price
        int billing_type
        timestamp started_at
        timestamp stopped_at
        bigint duration_seconds
        varchar(20) session_status
        boolean is_final
        boolean is_last_charge
    }

    minute_billing_record {
        varchar(36) id PK
        varchar(36) user_id FK
        timestamp billing_minute
        decimal compute_amount
        decimal storage_amount
        decimal total_amount
        bigint running_vm_seconds
        bigint total_storage_gb
        int vm_count
        varchar(30) billing_status
    }

    hourly_billing_record {
        varchar(36) id PK
        varchar(36) user_id FK
        timestamp billing_hour
        decimal compute_amount
        decimal storage_amount
        decimal total_amount
        bigint running_vm_seconds
        bigint total_storage_gb
        int vm_count
        varchar(30) billing_status
    }

    monthly_billing_record {
        varchar(36) id PK
        varchar(36) user_id FK
        timestamp billing_month
        decimal compute_amount
        decimal storage_amount
        decimal total_amount
        bigint running_vm_seconds
        bigint total_storage_gb
        int vm_count
        varchar(30) billing_status
    }

    pricing_history {
        varchar(36) id PK
        decimal vcpu_price_hour
        decimal ram_gb_price_hour
        decimal storage_gb_price_hour
        timestamp effective_from
        timestamp effective_to
        double rate
        int status
    }

    user_wallet ||--o{ topup_order : "nạp tiền"
    user_wallet ||--o{ wallet_transaction : "ghi nhận"
    user_wallet ||--o{ vm_usage_session : "theo dõi"
    user_wallet ||--o{ minute_billing_record : "chốt phút"
    user_wallet ||--o{ hourly_billing_record : "chốt giờ"
    user_wallet ||--o{ monthly_billing_record : "chốt tháng"
```

*Hình 3.13. Biểu đồ cơ sở dữ liệu cho phân hệ Ví điện tử & Tính cước*

---

#### e) Biểu đồ lớp thực thể và cơ sở dữ liệu của phân hệ Hỗ trợ & Trò chuyện (Support & Chat)

Phân hệ này phục vụ nhu cầu gửi phiếu yêu cầu hỗ trợ kỹ thuật giữa người dùng với quản trị viên và lưu trữ lịch sử các phiên trò chuyện (Chat).

Xác định được **4 đối tượng** cần quản lý:
- **Phiếu yêu cầu hỗ trợ** => Lớp `Ticket`: tiêu đề, nội dung chi tiết, trạng thái xử lý (`ticketStatus`), mức độ ưu tiên (`priority`), phân loại (`category`), danh sách hình ảnh đính kèm (`images`).
- **Bình luận phiếu hỗ trợ** => Lớp `TicketComment`: mã phiếu hỗ trợ (`ticketId`), nội dung bình luận, danh sách hình ảnh đính kèm (`images`).
- **Phiên trò chuyện** => Lớp `ChatSession`: mã người dùng (`userId`), tiêu đề cuộc hội thoại (`title`), số lượng token đã sử dụng (`tokenUsage`).
- **Tin nhắn trò chuyện** => Lớp `ChatMessage`: mã phiên trò chuyện (`sessionId`), vai trò người gửi (`senderRole`: user/assistant/system), nội dung tin nhắn (`content`), dữ liệu bổ sung dạng JSON (`metadata`), danh sách hình ảnh (`images`).

*Quan hệ giữa các lớp thực thể:*
- Một phiếu yêu cầu hỗ trợ có nhiều bình luận trao đổi => `Ticket` – `TicketComment` (**1-n**).
- Một phiên trò chuyện chứa nhiều tin nhắn => `ChatSession` – `ChatMessage` (**1-n**).

```mermaid
classDiagram
    class Ticket {
        -id : String
        -title : String
        -content : String
        -ticketStatus : Integer
        -priority : Integer
        -category : Integer
        -images : List~String~
        -status : int
        -createdUser : String
        -createdAt : LocalDateTime
    }

    class TicketComment {
        -id : String
        -ticketId : String
        -content : String
        -images : List~String~
        -status : int
        -createdUser : String
        -createdAt : LocalDateTime
    }

    class ChatSession {
        -id : String
        -userId : String
        -title : String
        -tokenUsage : Integer
        -status : int
        -createdAt : LocalDateTime
    }

    class ChatMessage {
        -id : String
        -sessionId : String
        -senderRole : String
        -content : String
        -metadata : String
        -images : List~String~
        -status : int
        -createdAt : LocalDateTime
    }

    Ticket "1" *-- "0..*" TicketComment
    ChatSession "1" *-- "0..*" ChatMessage
```

*Hình 3.14. Biểu đồ lớp thực thể cho phân hệ Hỗ trợ & Trò chuyện*

```mermaid
erDiagram
    ticket {
        varchar(36) id PK
        varchar(255) title
        text content
        int ticket_status
        int priority
        int category
        text images
        varchar(36) created_user FK
        timestamp created_at
        int status
    }

    ticket_comment {
        varchar(36) id PK
        varchar(36) ticket_id FK
        text content
        text images
        varchar(36) created_user FK
        timestamp created_at
        int status
    }

    chat_session {
        varchar(36) id PK
        varchar(36) user_id FK
        varchar(255) title
        int token_usage
        timestamp created_at
        int status
    }

    chat_message {
        varchar(36) id PK
        varchar(36) session_id FK
        varchar(50) sender_role
        text content
        text metadata
        text images
        timestamp created_at
        int status
    }

    ticket ||--o{ ticket_comment : "có"
    chat_session ||--o{ chat_message : "chứa"
```

*Hình 3.15. Biểu đồ cơ sở dữ liệu cho phân hệ Hỗ trợ & Trò chuyện*

---

#### f) Biểu đồ lớp thực thể và cơ sở dữ liệu của phân hệ Giám sát, Nhật ký & Cấu hình hệ thống (Observability & System)

Phân hệ này lưu trữ dữ liệu chuỗi thời gian về hiệu năng hạ tầng, nhật ký kiểm toán thao tác người dùng và các cờ bật/tắt tính năng toàn hệ thống.

Xác định được **3 đối tượng** cần quản lý:
- **Chỉ số hiệu năng** => Lớp `Metric`: mã tự tăng (`id`), mã máy được giám sát (`machineId`), loại máy (`machineType`: Server vật lý hoặc VM), mức sử dụng CPU (`cpuUsage`), mức sử dụng RAM (`ramUsage`), thời điểm thu thập (`collectedAt`).
- **Nhật ký hoạt động** => Lớp `ActivityLog`: mã phân hệ (`module`), mã hành động (`action`), địa chỉ IP (`ipAddress`), chuỗi thiết bị (`userAgent`), mô tả (`description`), thông báo lỗi (`errorMessage`), loại thiết bị (`deviceType`), hệ điều hành (`osName`), trình duyệt (`browserName`).
- **Tính năng hệ thống** => Lớp `SystemFeature`: mã tính năng (`featureCode`), trạng thái bật/tắt (`isEnabled`), mô tả (`description`).

*Quan hệ giữa các lớp thực thể:*
- Ba thực thể lưu trữ độc lập phục vụ giám sát, kiểm toán và cấu hình toàn cục: `Metric` liên kết lỏng (đa hình) tới `Server` hoặc `VirtualMachine` qua cặp thuộc tính `(machineId, machineType)`; `ActivityLog` liên kết tới `User` qua trường `createdUser`.

```mermaid
classDiagram
    class Metric {
        -id : Long
        -machineId : String
        -machineType : int
        -cpuUsage : Double
        -ramUsage : Double
        -collectedAt : LocalDateTime
    }

    class ActivityLog {
        -id : String
        -module : int
        -action : int
        -ipAddress : String
        -userAgent : String
        -description : String
        -errorMessage : String
        -deviceType : String
        -osName : String
        -browserName : String
        -createdUser : String
        -createdAt : LocalDateTime
        -status : int
    }

    class SystemFeature {
        -id : String
        -featureCode : Integer
        -isEnabled : Boolean
        -description : String
        -status : int
    }
```

*Hình 3.16. Biểu đồ lớp thực thể cho phân hệ Giám sát, Nhật ký & Cấu hình hệ thống*

```mermaid
erDiagram
    metric {
        bigint id PK
        varchar(36) machine_id
        int machine_type
        double cpu_usage
        double ram_usage
        timestamp collected_at
    }

    activity_log {
        varchar(36) id PK
        int module
        int action
        varchar(255) ip_address
        varchar(255) user_agent
        varchar(255) description
        varchar(255) error_message
        varchar(20) device_type
        varchar(50) os_name
        varchar(50) browser_name
        varchar(36) created_user FK
        timestamp created_at
        int status
    }

    system_feature {
        varchar(36) id PK
        int feature_code UK
        boolean is_enabled
        varchar(255) description
        int status
    }
```

*Hình 3.17. Biểu đồ cơ sở dữ liệu cho phân hệ Giám sát, Nhật ký & Cấu hình hệ thống*
