### 3.3.3. Biểu đồ lớp thiết kế của một số chức năng

Hệ thống **Infra-Cloud** gồm **khối Client (`infra-ui` - React/TypeScript)** giao tiếp trực tiếp với **khối Backend (`infra` - Spring Boot Monolith)** thông qua REST API (`axiosServices`) và SSE (`EventSource`). Để thể hiện liền mạch luồng phụ thuộc từ giao diện người dùng xuống tầng xử lý nghiệp vụ, tầng sự kiện bất đồng bộ (`@Async`), tầng Agent/SSH và cơ sở dữ liệu MySQL, mỗi chức năng trọng yếu dưới đây được gom chung cả **Frontend và Backend trong một biểu đồ lớp thiết kế thống nhất**:

1. **Chức năng Xác thực & Phân quyền truy cập (dùng chung)**
2. **Chức năng Khởi tạo máy ảo (Create Virtual Machine)**
3. **Chức năng Nạp tiền vào ví & xử lý Webhook PayOS (Top-up Wallet)**
4. **Chức năng Áp dụng & gỡ tường lửa cho máy ảo (Apply / Remove Firewall)**
5. **Chức năng Tạo & khôi phục bản sao lưu máy ảo (Snapshot Create & Revert)**
6. **Chức năng Gắn / gỡ cổng mạng trên máy ảo (Attach / Detach Port)**
7. **Chức năng Gắn / gỡ & mở rộng ổ cứng trên máy ảo (Attach / Detach / Resize Volume)**
8. **Chức năng Cấu hình chuyển tiếp cổng trên máy ảo (Port Forwarding)**

---

#### a) Chức năng Xác thực & Phân quyền truy cập

Các lớp trong biểu đồ:
- **Khối Client (`infra-ui`):** `LoginPage`, `AuthLogin`, `JWTProvider`, `AuthGuard`, `RoleGuard`, `axiosServices`.
- **Khối Backend (`infra`):** `SecurityConfig`, `SecurityFilter`, `AuthController`, `AuthLoginRequest`, `AuthResponse`, `AuthService`, `UserRepository`, `UserSessionRepository`, `User`, `UserSession`.

```mermaid
classDiagram
    %% ===== CLIENT (infra-ui) =====
    class LoginPage {
        -authWrapper : AuthWrapper
        -authLogin : AuthLogin
    }
    class AuthLogin {
        -email : string
        -password : string
        +handleClickShowPassword() void
        +handleSubmit(values) Promise~void~
    }
    class JWTProvider {
        -isLoggedIn : boolean
        -user : UserProfile
        +login(email : string, password : string) Promise~void~
        +logout() Promise~void~
    }
    class AuthGuard {
        +checkAuth() ReactElement
    }
    class axiosServices {
        -baseURL : string
        +post(url : string, data : any) Promise
    }

    %% ===== BACKEND (infra) =====
    class SecurityConfig {
        +filterChain(http : HttpSecurity) SecurityFilterChain
        +encoder() PasswordEncoder
    }
    class SecurityFilter {
        -authService : AuthService
        #doFilterInternal(req : HttpServletRequest, res : HttpServletResponse, chain : FilterChain) void
    }
    class AuthController {
        -authService : AuthService
        +login(req : AuthLoginRequest, request : HttpServletRequest) ResponseEntity~CommonResult~
        +refresh(refreshToken : String) ResponseEntity~CommonResult~
        +logout(request : HttpServletRequest) ResponseEntity~CommonResult~
    }
    class AuthLoginRequest {
        -email : String
        -password : String
    }
    class AuthResponse {
        -accessToken : String
        -refreshToken : String
    }
    class AuthService {
        -userRepository : UserRepository
        -userSessionRepository : UserSessionRepository
        -passwordEncoder : PasswordEncoder
        +login(req : AuthLoginRequest, request : HttpServletRequest) AuthResponse
        +checkToken(token : String) UserSessionResponse
    }
    class UserRepository {
        <<interface>>
        +findById(id : String) Optional~User~
        +findByEmail(email : String) Optional~User~
    }
    class UserSessionRepository {
        <<interface>>
        +findByRefreshJti(jti : String) Optional~UserSession~
        +save(session : UserSession) UserSession
    }
    class User {
        -id : String
        -email : String
        -password : String
        -roleType : Integer
        -status : int
    }
    class UserSession {
        -id : String
        -userId : String
        -accessJti : String
        -refreshJti : String
        -revoked : Boolean
    }

    LoginPage *-- AuthLogin
    AuthLogin --> JWTProvider : useAuth()
    AuthGuard --> JWTProvider
    JWTProvider --> axiosServices
    axiosServices ..> SecurityFilter : HTTP + Bearer JWT
    SecurityConfig --> SecurityFilter
    SecurityFilter --> AuthController
    SecurityFilter --> AuthService : checkToken()
    AuthController --> AuthService
    AuthController ..> AuthLoginRequest
    AuthController ..> AuthResponse
    AuthService --> UserRepository
    AuthService --> UserSessionRepository
    UserRepository ..> User
    UserSessionRepository ..> UserSession
```

*Hình 3.18. Biểu đồ lớp thiết kế chức năng Xác thực & Phân quyền truy cập*

---

#### b) Chức năng Khởi tạo máy ảo (Create Virtual Machine)

Các lớp trong biểu đồ:
- **Khối Client (`infra-ui`):** `ComputeServerPage`, `AddVirtualMachine`, `CloudImageDialog`, `NetworkDialog`, `SubnetDialog`, `SSHKeyDialog`, `virtualMachineApi`.
- **Khối Backend (`infra`):** `VirtualMachineController`, `VirtualMachineCreateRequest`, `VirtualMachineService`, `PortService`, `VolumeService`, `VmCreationEvent`, `VirtualMachineListener`, `VirtualMachineAgent`, `SshService`, `SseService`, `VirtualMachineRepository`, `ServerRepository`, `FlavorRepository`, `UserWalletRepository`, `VirtualMachine`, `Server`.

```mermaid
classDiagram
    %% ===== CLIENT (infra-ui) =====
    class ComputeServerPage {
        -vms : VirtualMachine[]
        +fetchVirtualMachine() Promise~void~
        +handleDelete(id : string) Promise~void~
    }
    class AddVirtualMachine {
        -name : string
        -selectedFlavor : Flavor
        -selectedImage : CloudImage
        -selectedSubnet : Subnet
        +fetchFlavorAggregate() Promise~void~
        +handleSubmit() Promise~void~
    }
    class CloudImageDialog {
        +onSelect(image : CloudImage) void
    }
    class SubnetDialog {
        +onSelect(subnet : Subnet) void
    }
    class SSHKeyDialog {
        +onSelect(sshKey : SSHKey) void
    }
    class virtualMachineApi {
        +create(vm : any) Promise~any~
        +getList(pageRequest : PageRequest) Promise~any~
    }

    %% ===== BACKEND (infra) =====
    class VirtualMachineController {
        -virtualMachineService : VirtualMachineService
        +create(req : VirtualMachineCreateRequest) ResponseEntity~CommonResult~
        +getList(pageable : Pageable, keyword : String, status : Integer) ResponseEntity~CommonResult~
    }
    class VirtualMachineCreateRequest {
        -name : String
        -flavorId : String
        -subnetId : String
        -cloudImageId : String
        -sshKeyId : String
    }
    class VirtualMachineService {
        -virtualMachineRepository : VirtualMachineRepository
        -flavorRepository : FlavorRepository
        -serverRepository : ServerRepository
        -userWalletRepository : UserWalletRepository
        -portService : PortService
        -volumeService : VolumeService
        -context : ApplicationContext
        +create(req : VirtualMachineCreateRequest) void
    }
    class PortService {
        +createNewPort(req : PortCreateRequest) Port
    }
    class VolumeService {
        +create(req : VolumeCreatedRequest) Volume
    }
    class VmCreationEvent {
        -id : String
        -serverId : String
        -request : VirtualMachineInstanceCreateRequest
    }
    class VirtualMachineListener {
        -virtualMachineAgent : VirtualMachineAgent
        -sseService : SseService
        -virtualMachineRepository : VirtualMachineRepository
        -serverRepository : ServerRepository
        +listenVmCreation(event : VmCreationEvent) void
    }
    class VirtualMachineAgent {
        -sshService : SshService
        +create(node : Node, request : VirtualMachineInstanceCreateRequest) String
    }
    class SshService {
        +executeScript(node : Node, script : InputStream, params : String, name : String) String
    }
    class SseService {
        +sendEvent(channel : String, data : Object) void
    }
    class VirtualMachineRepository {
        <<interface>>
        +save(vm : VirtualMachine) VirtualMachine
        +findById(id : String) Optional~VirtualMachine~
    }
    class ServerRepository {
        <<interface>>
        +findAllByKeyword(type : Integer, kw : String, status : Integer) List~Server~
        +allocateHoldingResources(id : String, cpu : Integer, ram : Float, disk : Float) int
    }
    class UserWalletRepository {
        <<interface>>
        +findByUserId(userId : String) Optional~UserWallet~
    }
    class VirtualMachine {
        -id : String
        -name : String
        -serverId : String
        -flavorId : String
        -subnetId : String
        -ip : String
        -status : int
    }
    class Server {
        -id : String
        -ip : String
        -cpu : Integer
        -ram : Float
        -holdingCpu : Integer
    }

    ComputeServerPage --> AddVirtualMachine
    ComputeServerPage --> virtualMachineApi
    AddVirtualMachine *-- CloudImageDialog
    AddVirtualMachine *-- SubnetDialog
    AddVirtualMachine *-- SSHKeyDialog
    AddVirtualMachine --> virtualMachineApi
    virtualMachineApi ..> VirtualMachineController : POST /api/virtual-machine/v1
    VirtualMachineController --> VirtualMachineService
    VirtualMachineController ..> VirtualMachineCreateRequest
    VirtualMachineService --> VirtualMachineRepository
    VirtualMachineService --> ServerRepository
    VirtualMachineService --> UserWalletRepository
    VirtualMachineService --> PortService
    VirtualMachineService --> VolumeService
    VirtualMachineService ..> VmCreationEvent : publishEvent()
    VirtualMachineListener ..> VmCreationEvent : @TransactionalEventListener
    VirtualMachineListener --> VirtualMachineAgent
    VirtualMachineListener --> SseService
    VirtualMachineListener --> VirtualMachineRepository
    VirtualMachineListener --> ServerRepository
    VirtualMachineAgent --> SshService
    VirtualMachineRepository ..> VirtualMachine
    ServerRepository ..> Server
```

*Hình 3.19. Biểu đồ lớp thiết kế chức năng Khởi tạo máy ảo*

---

#### c) Chức năng Nạp tiền vào ví & xử lý Webhook PayOS (Top-up Wallet)

Các lớp trong biểu đồ:
- **Khối Client (`infra-ui`):** `BillingPage`, `TopupDialog`, `BillingAlertBanner`, `billingApi`.
- **Khối Backend (`infra`):** `BillingController`, `TopupRequest`, `PayOSService`, `WalletService`, `PayOS` (SDK), `SseService`, `TopupOrderRepository`, `UserWalletRepository`, `WalletTransactionRepository`, `TopupOrder`, `UserWallet`, `WalletTransaction`.

```mermaid
classDiagram
    %% ===== CLIENT (infra-ui) =====
    class BillingPage {
        -wallet : WalletResponse
        -transactions : WalletTransaction[]
        -openTopup : boolean
        +fetchWallet() Promise~void~
        +handleRefresh() void
    }
    class TopupDialog {
        -open : boolean
        -amount : number
        -order : TopupOrder
        +handleCreatePayment() Promise~void~
        +handleCheckNow() Promise~void~
        +handleManualConfirm() Promise~void~
    }
    class billingApi {
        +getWallet() Promise~WalletResponse~
        +createTopup(amount : number, desc : string) Promise~TopupOrder~
        +getTopupOrder(orderCode : number) Promise~TopupOrder~
        +confirmTopupOrder(orderCode : number) Promise~TopupOrder~
    }

    %% ===== BACKEND (infra) =====
    class BillingController {
        -walletService : WalletService
        -payOSService : PayOSService
        +getWallet() ResponseEntity~CommonResult~
        +createTopupOrder(req : TopupRequest) ResponseEntity~CommonResult~
        +confirmTopupOrder(orderCode : Long) ResponseEntity~CommonResult~
        +handlePayOSWebhook(webhook : Webhook) ResponseEntity~Map~
    }
    class TopupRequest {
        -amount : BigDecimal
        -description : String
    }
    class PayOSService {
        -topupOrderRepo : TopupOrderRepository
        -walletService : WalletService
        -sseService : SseService
        -payOS : PayOS
        +createTopupLink(userId : String, amount : BigDecimal, desc : String) TopupOrder
        +manualConfirmOrder(orderCode : Long, userId : String) TopupOrder
        +processWebhook(webhook : Webhook) void
    }
    class WalletService {
        -walletRepo : UserWalletRepository
        -walletTxRepo : WalletTransactionRepository
        +getOrCreateWallet() WalletResponse
        +creditFundsWithRetry(userId : String, amount : BigDecimal, refId : String, desc : String, type : TransactionType) UserWallet
    }
    class PayOS {
        <<external SDK>>
        +paymentRequests() PaymentRequests
        +webhooks() Webhooks
    }
    class SseService {
        +sendEvent(channel : String, data : Object) void
    }
    class TopupOrderRepository {
        <<interface>>
        +save(order : TopupOrder) TopupOrder
        +findByOrderCode(orderCode : Long) Optional~TopupOrder~
    }
    class UserWalletRepository {
        <<interface>>
        +findByUserId(userId : String) Optional~UserWallet~
        +save(wallet : UserWallet) UserWallet
    }
    class WalletTransactionRepository {
        <<interface>>
        +save(tx : WalletTransaction) WalletTransaction
    }
    class TopupOrder {
        -id : String
        -orderCode : Long
        -userId : String
        -amount : BigDecimal
        -orderStatus : String
        -qrCode : String
    }
    class UserWallet {
        -id : String
        -userId : String
        -balance : BigDecimal
        -walletStatus : String
    }
    class WalletTransaction {
        -id : String
        -userId : String
        -amount : BigDecimal
        -balanceBefore : BigDecimal
        -balanceAfter : BigDecimal
    }

    BillingPage *-- TopupDialog
    BillingPage --> billingApi
    TopupDialog --> billingApi
    billingApi ..> BillingController : POST /api/billing/v1/topup
    BillingController --> PayOSService
    BillingController --> WalletService
    BillingController ..> TopupRequest
    PayOSService --> PayOS
    PayOSService --> WalletService
    PayOSService --> SseService
    PayOSService --> TopupOrderRepository
    WalletService --> UserWalletRepository
    WalletService --> WalletTransactionRepository
    TopupOrderRepository ..> TopupOrder
    UserWalletRepository ..> UserWallet
    WalletTransactionRepository ..> WalletTransaction
```

*Hình 3.20. Biểu đồ lớp thiết kế chức năng Nạp tiền vào ví & xử lý Webhook PayOS*

---

#### d) Chức năng Áp dụng & gỡ tường lửa cho máy ảo (Apply / Remove Firewall)

Các lớp trong biểu đồ:
- **Khối Client (`infra-ui`):** `VirtualMachineDetail`, `FirewallTab`, `FirewallRuleDialog`, `firewallApi`.
- **Khối Backend (`infra`):** `FirewallController`, `FirewallApplyRuleService`, `SshService`, `Node`, `FirewallApplyRuleRepository`, `FirewallRuleRepository`, `VirtualMachineRepository`, `RouterRepository`, `ServerRepository`, `FirewallApplyRule`, `FirewallRule`.

```mermaid
classDiagram
    %% ===== CLIENT (infra-ui) =====
    class VirtualMachineDetail {
        -vmId : string
        -activeTab : number
    }
    class FirewallTab {
        -vmId : string
        -appliedFirewalls : Firewall[]
        +fetchFirewalls() Promise~void~
        +handleApply(firewall : Firewall) Promise~void~
        +handleRemove(firewallId : string) Promise~void~
    }
    class FirewallRuleDialog {
        -open : boolean
        -rules : FirewallRule[]
        +onClose() void
    }
    class firewallApi {
        +attach(firewallId : string, vmId : string) Promise~any~
        +detach(firewallId : string, vmId : string) Promise~any~
        +refresh(vmId : string, firewallId : string) Promise~any~
    }

    %% ===== BACKEND (infra) =====
    class FirewallController {
        -firewallApplyRuleService : FirewallApplyRuleService
        +attach(firewallId : String, vmId : String) CommonResult
        +detach(firewallId : String, vmId : String) CommonResult
        +refresh(vmId : String, firewallId : String) CommonResult
    }
    class FirewallApplyRuleService {
        -firewallApplyRulesRepository : FirewallApplyRuleRepository
        -firewallRuleRepository : FirewallRuleRepository
        -virtualMachineRepository : VirtualMachineRepository
        -routerRepository : RouterRepository
        -serverRepository : ServerRepository
        -sshService : SshService
        +apply(vmId : String, firewallId : String) void
        +remove(vmId : String, firewallId : String) void
        +refresh(vmId : String, firewallId : String) void
    }
    class SshService {
        +executeCommand(node : Node, command : String) String
    }
    class FirewallApplyRuleRepository {
        <<interface>>
        +existsByVmId(vmId : String) boolean
        +save(entity : FirewallApplyRule) FirewallApplyRule
        +deleteByVmIdAndFirewallId(vmId : String, firewallId : String) void
    }
    class FirewallRuleRepository {
        <<interface>>
        +findAllByFirewallId(firewallId : String) List~FirewallRule~
    }
    class RouterRepository {
        <<interface>>
        +findByNetworkId(networkId : String) Optional~Router~
    }
    class FirewallApplyRule {
        -id : String
        -firewallId : String
        -vmId : String
    }
    class FirewallRule {
        -id : String
        -firewallId : String
        -protocol : Integer
        -portRange : String
        -action : String
    }

    VirtualMachineDetail *-- FirewallTab
    FirewallTab *-- FirewallRuleDialog
    FirewallTab --> firewallApi
    firewallApi ..> FirewallController : POST /api/firewall/v1/attach
    FirewallController --> FirewallApplyRuleService
    FirewallApplyRuleService --> FirewallApplyRuleRepository
    FirewallApplyRuleService --> FirewallRuleRepository
    FirewallApplyRuleService --> RouterRepository
    FirewallApplyRuleService --> SshService
    FirewallApplyRuleRepository ..> FirewallApplyRule
    FirewallRuleRepository ..> FirewallRule
```

*Hình 3.21. Biểu đồ lớp thiết kế chức năng Áp dụng & gỡ tường lửa cho máy ảo*

---

#### e) Chức năng Tạo & khôi phục bản sao lưu máy ảo (Snapshot Create & Revert)

Các lớp trong biểu đồ:
- **Khối Client (`infra-ui`):** `VirtualMachineDetail`, `SnapshotTab`, `SnapshotFormDialog`, `snapshotApi`.
- **Khối Backend (`infra`):** `SnapshotController`, `SnapshotCreateRequest`, `SnapshotService`, `SnapshotEvent`, `SnapshotListener`, `SnapshotAgent`, `SshService`, `SnapshotRepository`, `VirtualMachineRepository`, `ServerRepository`, `Snapshot`, `VirtualMachine`.

```mermaid
classDiagram
    %% ===== CLIENT (infra-ui) =====
    class VirtualMachineDetail {
        -vmId : string
        -activeTab : number
    }
    class SnapshotTab {
        -vmId : string
        -snapshots : Snapshot[]
        +fetchSnapshots() Promise~void~
        +handleRestore() void
        +handleDelete() void
        +handleConfirmAction() Promise~void~
    }
    class SnapshotFormDialog {
        -open : boolean
        -name : string
        -description : string
        +handleSubmit() Promise~void~
    }
    class snapshotApi {
        +create(snapshot : Snapshot) Promise~any~
        +revert(id : string) Promise~any~
        +deleteById(id : string) Promise~any~
    }

    %% ===== BACKEND (infra) =====
    class SnapshotController {
        -snapshotService : SnapshotService
        +create(req : SnapshotCreateRequest) ResponseEntity~CommonResult~
        +revert(id : String) CommonResult
        +delete(id : String) ResponseEntity~CommonResult~
    }
    class SnapshotCreateRequest {
        -name : String
        -description : String
        -vmId : String
    }
    class SnapshotService {
        -snapshotRepository : SnapshotRepository
        -virtualMachineRepository : VirtualMachineRepository
        -context : ApplicationContext
        +create(req : SnapshotCreateRequest) String
        +revert(id : String) void
        +delete(id : String) void
    }
    class SnapshotEvent {
        -snapshotId : String
        -fromImage : String
        -serverId : String
        -action : SnapshotAction
    }
    class SnapshotListener {
        -snapshotAgent : SnapshotAgent
        -serverRepository : ServerRepository
        +listen(event : SnapshotEvent) void
    }
    class SnapshotAgent {
        -sshService : SshService
        +create(node : Node, image : String, prefix : String) void
        +revert(node : Node, image : String, prefix : String) void
        +delete(node : Node, image : String, prefix : String) void
    }
    class SshService {
        +executeCommand(node : Node, command : String) String
    }
    class SnapshotRepository {
        <<interface>>
        +save(snapshot : Snapshot) Snapshot
        +findByIdAndStatus(id : String, status : int) Optional~Snapshot~
    }
    class VirtualMachineRepository {
        <<interface>>
        +findByIdAndStatus(id : String, status : int) Optional~VirtualMachine~
    }
    class Snapshot {
        -id : String
        -name : String
        -vmId : String
        -size : int
        -status : int
    }

    VirtualMachineDetail *-- SnapshotTab
    SnapshotTab *-- SnapshotFormDialog
    SnapshotTab --> snapshotApi
    SnapshotFormDialog --> snapshotApi
    snapshotApi ..> SnapshotController : POST /api/snapshot/v1
    SnapshotController --> SnapshotService
    SnapshotController ..> SnapshotCreateRequest
    SnapshotService --> SnapshotRepository
    SnapshotService --> VirtualMachineRepository
    SnapshotService ..> SnapshotEvent : publishEvent()
    SnapshotListener ..> SnapshotEvent : @EventListener @Async
    SnapshotListener --> SnapshotAgent
    SnapshotAgent --> SshService
    SnapshotRepository ..> Snapshot
```

*Hình 3.22. Biểu đồ lớp thiết kế chức năng Tạo & khôi phục bản sao lưu máy ảo*

---

#### f) Chức năng Gắn / gỡ cổng mạng trên máy ảo (Attach / Detach Port)

Các lớp trong biểu đồ:
- **Khối Client (`infra-ui`):** `VirtualMachineDetail`, `NetworkTab`, `AddNetworkDialog`, `portApi`.
- **Khối Backend (`infra`):** `PortController`, `PortCreateRequest`, `PortService`, `AttachPortEvent`, `AttachPortListener`, `NetworkAgentService`, `SshService`, `PortRepository`, `SubnetRepository`, `VirtualMachineRepository`, `Port`.

```mermaid
classDiagram
    %% ===== CLIENT (infra-ui) =====
    class VirtualMachineDetail {
        -vmId : string
        -activeTab : number
    }
    class NetworkTab {
        -vmId : string
        -ports : Port[]
        +fetchPorts() Promise~void~
        +handleSetupNat(vmId : string) Promise~void~
        +handleDelete() Promise~void~
    }
    class AddNetworkDialog {
        -open : boolean
        -selectedSubnetId : string
        +fetchSubnets(networkId : string) Promise~void~
        +handleSubmit() void
    }
    class portApi {
        +getList(device : number, deviceId : string) Promise~any~
        +attachPort(port : Port) Promise~any~
        +detachPort(id : string) Promise~any~
    }

    %% ===== BACKEND (infra) =====
    class PortController {
        -portService : PortService
        +create(req : PortCreateRequest) ResponseEntity~CommonResult~
        +getList(deviceType : Integer, deviceId : String) ResponseEntity~CommonResult~
        +detach(id : String) ResponseEntity~CommonResult~
    }
    class PortCreateRequest {
        -subnetId : String
        -deviceId : String
        -deviceType : Integer
    }
    class PortService {
        -portRepository : PortRepository
        -subnetRepository : SubnetRepository
        -virtualMachineRepository : VirtualMachineRepository
        -context : ApplicationContext
        +createNewPort(request : PortCreateRequest) Port
        +detachPort(portId : String) void
    }
    class AttachPortEvent {
        -portId : String
        -action : int
    }
    class AttachPortListener {
        -portRepository : PortRepository
        -networkAgentService : NetworkAgentService
        -sshService : SshService
        +listen(event : AttachPortEvent) void
    }
    class NetworkAgentService {
        -sshService : SshService
        +attachInterface(node : Node, vmId : String, port : Port) void
        +detachInterface(node : Node, vmId : String, port : Port) void
    }
    class SshService {
        +executeCommand(node : Node, command : String) String
    }
    class PortRepository {
        <<interface>>
        +save(port : Port) Port
        +findById(id : String) Optional~Port~
    }
    class SubnetRepository {
        <<interface>>
        +findById(id : String) Optional~Subnet~
    }
    class Port {
        -id : String
        -iface : String
        -subnetId : String
        -deviceId : String
        -macAddress : String
        -ip : String
    }

    VirtualMachineDetail *-- NetworkTab
    NetworkTab *-- AddNetworkDialog
    NetworkTab --> portApi
    AddNetworkDialog --> portApi
    portApi ..> PortController : POST /api/port/v1
    PortController --> PortService
    PortController ..> PortCreateRequest
    PortService --> PortRepository
    PortService --> SubnetRepository
    PortService ..> AttachPortEvent : publishEvent()
    AttachPortListener ..> AttachPortEvent : @TransactionalEventListener
    AttachPortListener --> NetworkAgentService
    AttachPortListener --> SshService
    NetworkAgentService --> SshService
    PortRepository ..> Port
```

*Hình 3.23. Biểu đồ lớp thiết kế chức năng Gắn / gỡ cổng mạng trên máy ảo*

---

#### g) Chức năng Gắn / gỡ & mở rộng ổ cứng trên máy ảo (Attach / Detach / Resize Volume)

Các lớp trong biểu đồ:
- **Khối Client (`infra-ui`):** `VirtualMachineDetail`, `BlockStorageTab`, `AttachVolumeDialog`, `VolumeFormDialog`, `volumeApi`.
- **Khối Backend (`infra`):** `VolumeController`, `AttachVolumeRequest`, `VolumeResizeRequest`, `VolumeService`, `VolumeAgent`, `SshService`, `VolumeRepository`, `VirtualMachineRepository`, `ServerRepository`, `Volume`.

```mermaid
classDiagram
    %% ===== CLIENT (infra-ui) =====
    class VirtualMachineDetail {
        -vmId : string
        -activeTab : number
    }
    class BlockStorageTab {
        -vmId : string
        -volumes : Volume[]
        +fetchVolumes() Promise~void~
        +handleDetach() Promise~void~
    }
    class AttachVolumeDialog {
        -open : boolean
        -selectedVolumeId : string
        +fetchVolumes() Promise~void~
        +handleAttach() Promise~void~
    }
    class VolumeFormDialog {
        -open : boolean
        -name : string
        -sizeGB : number
        +handleSubmit() Promise~void~
    }
    class volumeApi {
        +create(volume : Volume) Promise~any~
        +attach(volume : Volume) Promise~any~
        +detach(volume : Volume) Promise~any~
        +resize(volumeId : string, sizeGB : number) Promise~any~
    }

    %% ===== BACKEND (infra) =====
    class VolumeController {
        -volumeService : VolumeService
        +create(req : VolumeCreatedRequest) ResponseEntity~CommonResult~
        +attach(request : AttachVolumeRequest) ResponseEntity~CommonResult~
        +detach(request : DetachVolumeRequest) ResponseEntity~CommonResult~
        +resize(req : VolumeResizeRequest) ResponseEntity~CommonResult~
    }
    class AttachVolumeRequest {
        -volumeId : String
        -vmId : String
    }
    class VolumeResizeRequest {
        -volumeId : String
        -sizeGB : Integer
    }
    class VolumeService {
        -volumeRepository : VolumeRepository
        -serverRepository : ServerRepository
        -virtualMachineRepository : VirtualMachineRepository
        -volumeAgent : VolumeAgent
        +create(req : VolumeCreatedRequest) Volume
        +attach(request : AttachVolumeRequest) void
        +detach(request : DetachVolumeRequest) void
        +resize(request : VolumeResizeRequest) void
    }
    class VolumeAgent {
        -sshService : SshService
        +create(node : Node, image : String, sizeGb : Integer) void
        +attach(node : Node, vmId : String, image : String) void
        +detach(node : Node, vmId : String, image : String) void
        +resize(node : Node, image : String, sizeGb : Integer) void
    }
    class SshService {
        +executeScript(node : Node, script : InputStream, params : String, name : String) String
    }
    class VolumeRepository {
        <<interface>>
        +save(volume : Volume) Volume
        +findById(id : String) Optional~Volume~
    }
    class VirtualMachineRepository {
        <<interface>>
        +findOneById(vmId : String) Optional~VirtualMachineResponse~
    }
    class Volume {
        -id : String
        -name : String
        -sizeGB : Integer
        -virtualMachineId : String
        -status : int
        +getImage() String
    }

    VirtualMachineDetail *-- BlockStorageTab
    BlockStorageTab *-- AttachVolumeDialog
    BlockStorageTab *-- VolumeFormDialog
    BlockStorageTab --> volumeApi
    AttachVolumeDialog --> volumeApi
    VolumeFormDialog --> volumeApi
    volumeApi ..> VolumeController : POST /api/volume/v1/attach
    VolumeController --> VolumeService
    VolumeController ..> AttachVolumeRequest
    VolumeController ..> VolumeResizeRequest
    VolumeService --> VolumeRepository
    VolumeService --> VirtualMachineRepository
    VolumeService --> VolumeAgent
    VolumeAgent --> SshService
    VolumeRepository ..> Volume
```

*Hình 3.24. Biểu đồ lớp thiết kế chức năng Gắn / gỡ & mở rộng ổ cứng trên máy ảo*

---

#### h) Chức năng Cấu hình chuyển tiếp cổng trên máy ảo (Port Forwarding)

Các lớp trong biểu đồ:
- **Khối Client (`infra-ui`):** `VirtualMachineDetail`, `PortForwardingTab`, `portForwardingApi`.
- **Khối Backend (`infra`):** `PortForwardingController`, `PortForwardingRequest`, `PortForwardingService`, `PortForwardingEvent`, `PortForwardingListener`, `CloudflareService`, `SshService`, `PortForwardingRepository`, `VirtualMachineRepository`, `PortForwarding`.

```mermaid
classDiagram
    %% ===== CLIENT (infra-ui) =====
    class VirtualMachineDetail {
        -vmId : string
        -activeTab : number
    }
    class PortForwardingTab {
        -vmId : string
        -rules : PortForwarding[]
        -vmPort : number
        -serverPort : number
        -isHttp : boolean
        -prefixDomain : string
        +fetchPortForwarding() Promise~void~
        +handleCreate() Promise~void~
        +handleDelete(id : string) Promise~void~
    }
    class portForwardingApi {
        +create(pf : PortForwarding) Promise~any~
        +getList(vmId : string, pageRequest : PageRequest) Promise~any~
        +deleteById(id : string) Promise~any~
    }

    %% ===== BACKEND (infra) =====
    class PortForwardingController {
        -portForwardingService : PortForwardingService
        +create(req : PortForwardingRequest) ResponseEntity~CommonResult~
        +getList(vmId : String, pageable : Pageable) ResponseEntity~CommonResult~
        +delete(id : String) ResponseEntity~CommonResult~
    }
    class PortForwardingRequest {
        -vmId : String
        -vmPort : int
        -serverPort : int
        -isHttp : Boolean
        -prefixDomain : String
    }
    class PortForwardingService {
        -portForwardingRepository : PortForwardingRepository
        -virtualMachineRepository : VirtualMachineRepository
        -routerRepository : RouterRepository
        -context : ApplicationContext
        +create(req : PortForwardingRequest) PortForwarding
        +delete(id : String) void
    }
    class PortForwardingEvent {
        -portForwardingId : String
        -action : int
    }
    class PortForwardingListener {
        -portForwardingRepository : PortForwardingRepository
        -cloudflareService : CloudflareService
        -sshService : SshService
        +listen(event : PortForwardingEvent) void
    }
    class CloudflareService {
        +createDnsRecord(req : CloudflareRequest) void
        +deleteDnsRecord(prefixDomain : String) void
    }
    class SshService {
        +executeScript(node : Node, script : InputStream, params : String, name : String) String
    }
    class PortForwardingRepository {
        <<interface>>
        +save(pf : PortForwarding) PortForwarding
        +findOneByKeyword(serverId : String, port : Integer, vmId : String, id : String, prefix : String) Optional~PortForwarding~
    }
    class PortForwarding {
        -id : String
        -vmId : String
        -vmPort : int
        -serverPort : int
        -isHttp : Boolean
        -prefixDomain : String
        -status : int
    }

    VirtualMachineDetail *-- PortForwardingTab
    PortForwardingTab --> portForwardingApi
    portForwardingApi ..> PortForwardingController : POST /api/port-forwarding/v1
    PortForwardingController --> PortForwardingService
    PortForwardingController ..> PortForwardingRequest
    PortForwardingService --> PortForwardingRepository
    PortForwardingService ..> PortForwardingEvent : publishEvent()
    PortForwardingListener ..> PortForwardingEvent : @TransactionalEventListener
    PortForwardingListener --> CloudflareService
    PortForwardingListener --> SshService
    PortForwardingListener --> PortForwardingRepository
    PortForwardingRepository ..> PortForwarding
```

*Hình 3.25. Biểu đồ lớp thiết kế chức năng Cấu hình chuyển tiếp cổng trên máy ảo*
