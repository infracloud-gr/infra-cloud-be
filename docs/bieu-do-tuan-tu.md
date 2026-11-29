### 3.3.4. Biểu đồ tuần tự một số chức năng

Phần này trình bày kịch bản chi tiết từng bước (tương ứng 1-1 giữa từng lời gọi hàm và giá trị trả về) kèm biểu đồ tuần tự cho **7 chức năng cốt lõi** của hệ thống **Infra-Cloud**:

1. **Chức năng Khởi tạo máy ảo (Create Virtual Machine)**
2. **Chức năng Nạp tiền vào ví & xử lý Webhook PayOS (Top-up Wallet)**
3. **Chức năng Áp dụng tường lửa cho máy ảo (Apply Firewall)**
4. **Chức năng Tạo & khôi phục bản sao lưu máy ảo (Snapshot Create & Revert)**
5. **Chức năng Gắn ổ cứng cho máy ảo (Attach Volume)**
6. **Chức năng Cấu hình chuyển tiếp cổng trên máy ảo (Port Forwarding)**
7. **Chức năng Thêm mạng con (gắn cổng mạng) vào máy ảo (Attach Subnet / Port to VM)**

---

#### a) Chức năng Khởi tạo máy ảo (Create Virtual Machine)

*Kịch bản:*
1. Tại giao diện danh sách máy ảo `ComputeServerPage.tsx`, người dùng nhấn nút tạo máy ảo.
2. Giao diện tạo máy ảo `AddVirtualMachine.tsx` hiện lên.
3. Người dùng chọn cấu hình (`Flavor`), ảnh hệ điều hành (`CloudImage`), mạng con (`Subnet`), tùy chọn `SSHKey`, nhập tên máy ảo và nhấn nút tạo.
4. Lớp giao diện `AddVirtualMachine.tsx` gọi API `POST /api/virtual-machine/v1` đi qua lớp `SecurityFilter`.
5. Lớp `SecurityFilter` gọi lớp `AuthService` để thực hiện hàm `checkToken(token)` nhằm xác thực JWT token.
6. Lớp `AuthService` trả về đối tượng `UserSessionResponse` hợp lệ cho lớp `SecurityFilter`.
7. Lớp `SecurityFilter` nạp thông tin xác thực vào `SecurityContextHolder` và chuyển yêu cầu đến lớp `VirtualMachineController` thực hiện hàm `create()`.
8. Lớp `VirtualMachineController` gọi lớp `VirtualMachineService` để thực hiện hàm `create()`.
9. Lớp `VirtualMachineService` gọi lớp `FlavorRepository` thực hiện hàm `findById()` để lấy thông số gói cấu hình và đơn giá (`price`).
10. Lớp `FlavorRepository` trả về đối tượng `Flavor` cho lớp `VirtualMachineService`.
11. Lớp `VirtualMachineService` gọi lớp `UserWalletRepository` thực hiện hàm `findByUserId()` để kiểm tra ví đang `ACTIVE`, có số dư lớn hơn 0 và lớn hơn đơn giá của gói cấu hình (`balance > flavor.getPrice()`).
12. Lớp `UserWalletRepository` trả về đối tượng `UserWallet` cho lớp `VirtualMachineService`.
13. Lớp `VirtualMachineService` gọi lớp `ServerRepository` thực hiện hàm `findAllByKeyword()` để tìm Compute Server phù hợp ngưỡng CPU/RAM.
14. Lớp `ServerRepository` trả về danh sách `Server` cho lớp `VirtualMachineService`.
15. Lớp `VirtualMachineService` gọi lớp `ServerRepository` thực hiện hàm `allocateHoldingResources()` để giữ chỗ tài nguyên trên Compute Server đã chọn.
16. Lớp `ServerRepository` trả về số bản ghi cập nhật thành công cho lớp `VirtualMachineService`.
17. Lớp `VirtualMachineService` gọi lớp `PortService` thực hiện hàm `createNewPort()` với loại thiết bị `VM_INSTANCE`.
18. Lớp `PortService` gọi lớp `SubnetRepository` thực hiện hàm `findById()` để lấy thông tin dải CIDR và khoảng IP của Subnet.
19. Lớp `SubnetRepository` trả về đối tượng `Subnet` cho lớp `PortService`.
20. Lớp `PortService` sinh địa chỉ MAC, tên giao diện `iface`, kiểm tra tính duy nhất và duyệt dải IP khả dụng để tìm IP trống chưa tồn tại trong `PortRepository`.
21. Lớp `PortService` gọi lớp thực thể `Port` để khởi tạo và gán các thuộc tính (`subnetId`, `deviceId`, `iface`, `macAddress`, `ip`, `deviceType`, `portType`, `status`).
22. Lớp thực thể `Port` trả về đối tượng `port` đã đóng gói cho lớp `PortService`.
23. Lớp `PortService` gọi lớp `PortRepository` thực hiện hàm `save(port)` để lưu cổng mạng cho máy ảo.
24. Lớp `PortRepository` trả về đối tượng `Port` đã lưu cho lớp `PortService`.
25. Lớp `PortService` trả về đối tượng `Port` cho lớp `VirtualMachineService`.
26. Lớp `VirtualMachineService` gọi lớp `RouterService` thực hiện hàm `create()` để kiểm tra hoặc khởi tạo `Router` nội bộ (`INTERNAL`) cho Network.
27. Lớp `RouterService` gọi lớp `RouterRepository` thực hiện hàm `findByNetworkId()` để kiểm tra Network đã có Router hay chưa.
28. Lớp `RouterRepository` trả về `Optional.empty()` (chưa có Router) cho lớp `RouterService`.
29. Lớp `RouterService` gọi lớp thực thể `Router` để khởi tạo và gán các thuộc tính (`name`, `type = INTERNAL`, `networkId`).
30. Lớp thực thể `Router` trả về đối tượng `router` cho lớp `RouterService`.
31. Lớp `RouterService` gọi lớp `RouterRepository` thực hiện hàm `save(router)` để lưu Router mới vào cơ sở dữ liệu.
32. Lớp `RouterRepository` trả về đối tượng `Router` đã lưu cho lớp `RouterService`.
33. Lớp `RouterService` trả về đối tượng `Router` cho lớp `VirtualMachineService`.
34. Lớp `VirtualMachineService` gọi lớp `PortService` thực hiện hàm `createNewPort()` với loại thiết bị `ROUTER` cho `routerId` và `subnetId`.
35. Lớp `PortService` gọi lớp `PortRepository` thực hiện hàm `findOneByKeyword()` để kiểm tra Router đã có cổng trên Subnet này hay chưa.
36. Lớp `PortRepository` trả về `Optional.empty()` (chưa có cổng Router) cho lớp `PortService`.
37. Lớp `PortService` gọi lớp `SubnetRepository` thực hiện hàm `findById()` để lấy thông tin `gatewayIp` của Subnet.
38. Lớp `SubnetRepository` trả về đối tượng `Subnet` cho lớp `PortService`.
39. Lớp `PortService` sinh địa chỉ MAC, tên giao diện `iface` duy nhất và gọi lớp thực thể `Port` để khởi tạo và gán các thuộc tính (`subnetId`, `deviceId = routerId`, `deviceType = ROUTER`, `portType = NORMAL`, `ip = gatewayIp`, `macAddress`, `iface`).
40. Lớp thực thể `Port` trả về đối tượng `port` cho lớp `PortService`.
41. Lớp `PortService` gọi lớp `PortRepository` thực hiện hàm `save(port)` để lưu cổng gateway của Router.
42. Lớp `PortRepository` trả về đối tượng `Port` của Router đã lưu cho lớp `PortService`.
43. Lớp `PortService` trả về đối tượng `Port` của Router cho lớp `VirtualMachineService`.
44. Lớp `VirtualMachineService` gọi lớp thực thể `VirtualMachine` để khởi tạo và gán đầy đủ các thuộc tính (`name`, `flavorId`, `vcpu`, `ram`, `rootDisk`, `serverId`, `subnetId`, `portId`, `ip`, `cloudImageId`, `sshId`, `password`, `code`, `status = CREATING`).
45. Lớp thực thể `VirtualMachine` trả về đối tượng `virtualMachine` cho lớp `VirtualMachineService`.
46. Lớp `VirtualMachineService` gọi lớp `VirtualMachineRepository` thực hiện hàm `save(virtualMachine)`.
47. Lớp `VirtualMachineRepository` trả về đối tượng `VirtualMachine` đã lưu cho lớp `VirtualMachineService`.
48. Lớp `VirtualMachineService` gọi lớp `VmCreationEvent` để khởi tạo và đóng gói dữ liệu sự kiện (`id`, `name`, `serverId`, `ip`, `mac`, `gateway`, `cidr`, `vcpu`, `ram`, `rootDisk`, `cloudImagePath`, `sshPublicKey`, `libvirtNetwork`).
49. Lớp `VmCreationEvent` trả về đối tượng `event` cho lớp `VirtualMachineService`.
50. Lớp `VirtualMachineService` gọi hàm `publishEvent(event)` phát sự kiện bất đồng bộ `VmCreationEvent` tới lớp `VirtualMachineListener`.
51. Lớp `VirtualMachineService` trả về `void` cho lớp `VirtualMachineController`.
52. Lớp `VirtualMachineController` trả về `CommonResult.success(null)` cho lớp `SecurityFilter`.
53. Lớp `SecurityFilter` trả về kết quả cho lớp giao diện `AddVirtualMachine.tsx`.
54. Lớp giao diện `AddVirtualMachine.tsx` điều hướng về `ComputeServerPage.tsx` và hiển thị máy ảo ở trạng thái `CREATING`.
55. Sau khi transaction commit, lớp `VirtualMachineListener` nhận sự kiện `VmCreationEvent` và thực hiện hàm bất đồng bộ `listenVmCreation(event)`.
56. Lớp `VirtualMachineListener` gọi lớp `VirtualMachineRepository` thực hiện hàm `findById(event.getId())` để lấy thông tin máy ảo.
57. Lớp `VirtualMachineRepository` trả về đối tượng `VirtualMachine` cho lớp `VirtualMachineListener`.
58. Lớp `VirtualMachineListener` gọi lớp `ServerRepository` thực hiện hàm `findById(event.getServerId())` để lấy thông tin Compute Server.
59. Lớp `ServerRepository` trả về đối tượng `Server` cho lớp `VirtualMachineListener`.
60. Lớp `VirtualMachineListener` gọi lớp `ServerRepository` thực hiện hàm `findAllByKeyword(STORAGE, ACTIVE)` để lấy danh sách địa chỉ Ceph Monitors.
61. Lớp `ServerRepository` trả về danh sách Storage Server cho lớp `VirtualMachineListener`.
62. Lớp `VirtualMachineListener` sao chép dữ liệu từ `event` sang đối tượng `VirtualMachineInstanceCreateRequest` và gán danh sách `cephMonitors`.
63. Lớp `VirtualMachineListener` gọi lớp `VirtualMachineAgent` thực hiện hàm `create(node, request)`.
64. Lớp `VirtualMachineAgent` gọi lớp `SshService` thực hiện hàm `executeScript()` để đẩy và chạy kịch bản tạo máy ảo KVM/Libvirt + Ceph RBD trên `ComputeServer`.
65. `ComputeServer` thực thi xong và trả về chuỗi kết quả (`STATUS:SUCCESS`) cho lớp `SshService`.
66. Lớp `SshService` trả về chuỗi kết quả cho lớp `VirtualMachineAgent`.
67. Lớp `VirtualMachineAgent` trả về kết quả `result` cho lớp `VirtualMachineListener`.
68. Lớp `VirtualMachineListener` gọi lớp thực thể `VirtualMachine` thực hiện hàm `setStatus(ACTIVE)`.
69. Lớp thực thể `VirtualMachine` trả về đối tượng `virtualMachine` cho lớp `VirtualMachineListener`.
70. Lớp `VirtualMachineListener` gọi lớp `ServerRepository` thực hiện hàm `commitHoldingResources()` để chuyển tài nguyên giữ chỗ (`holding`) sang tài nguyên đang sử dụng (`used`).
71. Lớp `ServerRepository` trả về kết quả cập nhật cho lớp `VirtualMachineListener`.
72. Lớp `VirtualMachineListener` gọi lớp `VmUsageSessionRepository` thực hiện hàm `findCurrentRunningSession(vmId)` để kiểm tra phiên tính cước đang chạy.
73. Lớp `VmUsageSessionRepository` trả về `Optional.empty()` cho lớp `VirtualMachineListener`.
74. Lớp `VirtualMachineListener` gọi lớp `FlavorRepository` thực hiện hàm `findById(flavorId)` để lấy đơn giá (`price`) và `billingType`.
75. Lớp `FlavorRepository` trả về đối tượng `Flavor` cho lớp `VirtualMachineListener`.
76. Lớp `VirtualMachineListener` gọi lớp thực thể `VmUsageSession` để khởi tạo và gán các thuộc tính (`vmId`, `userId`, `serverId`, `vcpu`, `ramGb`, `rootDiskGb`, `price`, `billingType`, `startedAt`, `sessionStatus = RUNNING`).
77. Lớp thực thể `VmUsageSession` trả về đối tượng `session` cho lớp `VirtualMachineListener`.
78. Lớp `VirtualMachineListener` gọi lớp `VmUsageSessionRepository` thực hiện hàm `save(session)` để lưu phiên tính cước mới.
79. Lớp `VmUsageSessionRepository` trả về đối tượng `VmUsageSession` đã lưu cho lớp `VirtualMachineListener`.
80. Lớp `VirtualMachineListener` gọi lớp `VirtualMachineRepository` thực hiện hàm `save(virtualMachine)` (trong khối `finally`) để lưu trạng thái `ACTIVE` của máy ảo.
81. Lớp `VirtualMachineRepository` trả về đối tượng `VirtualMachine` đã lưu cho lớp `VirtualMachineListener`.
82. Lớp `VirtualMachineListener` gọi lớp `SseService` thực hiện hàm `sendEvent("/vm-list/{userId}", true)` đẩy sự kiện cập nhật thời gian thực về giao diện `ComputeServerPage.tsx`.
83. Lớp `SseService` trả về `void` cho lớp `VirtualMachineListener`.
84. Lớp giao diện `ComputeServerPage.tsx` nhận sự kiện SSE và cập nhật hiển thị trạng thái máy ảo thành `ACTIVE` cho người dùng.

```mermaid
sequenceDiagram
    actor User as Người dùng
    participant UI as AddVirtualMachine.tsx
    participant Filter as SecurityFilter
    participant Auth as AuthService
    participant Ctrl as VirtualMachineController
    participant Svc as VirtualMachineService
    participant FlavorRepo as FlavorRepository
    participant WalletRepo as UserWalletRepository
    participant ServerRepo as ServerRepository
    participant PortSvc as PortService
    participant SubnetRepo as SubnetRepository
    participant PortEntity as Port
    participant PortRepo as PortRepository
    participant RouterSvc as RouterService
    participant RouterEntity as Router
    participant RouterRepo as RouterRepository
    participant VmEntity as VirtualMachine
    participant VmRepo as VirtualMachineRepository
    participant VmEvent as VmCreationEvent
    participant Listener as VirtualMachineListener
    participant Agent as VirtualMachineAgent
    participant SSH as SshService
    participant Node as ComputeServer (KVM/Ceph)
    participant SessionEntity as VmUsageSession
    participant SessionRepo as VmUsageSessionRepository
    participant SSE as SseService

    User->>UI: 1-3. Chọn cấu hình VM & nhấn Tạo
    UI->>Filter: 4. POST /api/virtual-machine/v1 (Bearer JWT)
    Filter->>Auth: 5. checkToken(token)
    Auth-->>Filter: 6. Trả về UserSessionResponse
    Filter->>Ctrl: 7. create(VirtualMachineCreateRequest)
    Ctrl->>Svc: 8. create(req)
    Svc->>FlavorRepo: 9. findById(flavorId)
    FlavorRepo-->>Svc: 10. Trả về Flavor (vcpu, ram, rootDisk, price)
    Svc->>WalletRepo: 11. findByUserId(currentUserId) kiểm tra ACTIVE & balance > flavor.price
    WalletRepo-->>Svc: 12. Trả về UserWallet hợp lệ
    Svc->>ServerRepo: 13. findAllByKeyword(COMPUTE, ACTIVE)
    ServerRepo-->>Svc: 14. Trả về List<Server>
    Svc->>ServerRepo: 15. allocateHoldingResources(serverId, cpu, ram, disk)
    ServerRepo-->>Svc: 16. Trả về held > 0
    Svc->>PortSvc: 17. createNewPort(VM_INSTANCE, subnetId, vmId)
    PortSvc->>SubnetRepo: 18. findById(subnetId)
    SubnetRepo-->>PortSvc: 19. Trả về Subnet
    PortSvc->>PortRepo: 20. Sinh MAC, iface & kiểm tra IP trống trên Subnet
    PortSvc->>PortEntity: 21. Khởi tạo & set thuộc tính (subnetId, deviceId, iface, mac, ip, status)
    PortEntity-->>PortSvc: 22. Trả về đối tượng Port
    PortSvc->>PortRepo: 23. save(port)
    PortRepo-->>PortSvc: 24. Trả về Port đã lưu
    PortSvc-->>Svc: 25. Trả về Port (id, ip, macAddress)
    Svc->>RouterSvc: 26. create(RouterCreateRequest [INTERNAL, networkId])
    RouterSvc->>RouterRepo: 27. findByNetworkId(networkId)
    RouterRepo-->>RouterSvc: 28. Trả về Optional.empty() (chưa có Router)
    RouterSvc->>RouterEntity: 29. Khởi tạo & set thuộc tính (name, type, networkId)
    RouterEntity-->>RouterSvc: 30. Trả về đối tượng Router
    RouterSvc->>RouterRepo: 31. save(router)
    RouterRepo-->>RouterSvc: 32. Trả về Router đã lưu
    RouterSvc-->>Svc: 33. Trả về Router
    Svc->>PortSvc: 34. createNewPort(ROUTER, subnetId, routerId)
    PortSvc->>PortRepo: 35. findOneByKeyword(subnetId, ROUTER, routerId)
    PortRepo-->>PortSvc: 36. Trả về Optional.empty() (chưa có cổng Router)
    PortSvc->>SubnetRepo: 37. findById(subnetId)
    SubnetRepo-->>PortSvc: 38. Trả về Subnet (gatewayIp)
    PortSvc->>PortEntity: 39. Khởi tạo & set thuộc tính (deviceId=routerId, ROUTER, ip=gatewayIp, mac, iface)
    PortEntity-->>PortSvc: 40. Trả về đối tượng Port
    PortSvc->>PortRepo: 41. save(port)
    PortRepo-->>PortSvc: 42. Trả về Port Router đã lưu
    PortSvc-->>Svc: 43. Trả về Port Router
    Svc->>VmEntity: 44. Khởi tạo & set thuộc tính (name, flavorId, serverId, portId, ip, code, CREATING)
    VmEntity-->>Svc: 45. Trả về đối tượng VirtualMachine
    Svc->>VmRepo: 46. save(virtualMachine)
    VmRepo-->>Svc: 47. Trả về VirtualMachine đã lưu
    Svc->>VmEvent: 48. Khởi tạo & đóng gói dữ liệu sự kiện (id, name, serverId, ip, mac, ...)
    VmEvent-->>Svc: 49. Trả về đối tượng event
    Svc--)Listener: 50. publishEvent(event)
    Svc-->>Ctrl: 51. Trả về void
    Ctrl-->>Filter: 52. Trả về CommonResult.success
    Filter-->>UI: 53. Trả về 200 OK
    UI-->>User: 54. Hiển thị máy ảo trạng thái CREATING

    rect rgb(224, 242, 254)
        Note over Listener,SSE: 55. Xử lý bất đồng bộ listenVmCreation(event) (@Async @TransactionalEventListener)
        Listener->>VmRepo: 56. findById(event.getId())
        VmRepo-->>Listener: 57. Trả về VirtualMachine
        Listener->>ServerRepo: 58. findById(event.getServerId())
        ServerRepo-->>Listener: 59. Trả về Server (Compute)
        Listener->>ServerRepo: 60. findAllByKeyword(STORAGE, ACTIVE) lấy Ceph Monitors
        ServerRepo-->>Listener: 61. Trả về List<Server> (Storage)
        Listener->>Agent: 62-63. Đóng gói request & gọi create(node, request)
        Agent->>SSH: 64. executeScript(node, setup-vm.sh, params)
        SSH->>Node: Thực thi kịch bản tạo KVM/Libvirt + Ceph RBD
        Node-->>SSH: 65. Trả về kết quả (STATUS:SUCCESS)
        SSH-->>Agent: 66. Trả về chuỗi kết quả
        Agent-->>Listener: 67. Trả về result
        Listener->>VmEntity: 68. setStatus(ACTIVE)
        VmEntity-->>Listener: 69. Trả về đối tượng virtualMachine
        Listener->>ServerRepo: 70. commitHoldingResources(serverId, vcpu, ram, rootDisk)
        ServerRepo-->>Listener: 71. Trả về kết quả cập nhật
        Listener->>SessionRepo: 72. findCurrentRunningSession(vmId)
        SessionRepo-->>Listener: 73. Trả về Optional.empty()
        Listener->>FlavorRepo: 74. findById(flavorId) lấy price & billingType
        FlavorRepo-->>Listener: 75. Trả về Flavor
        Listener->>SessionEntity: 76. Khởi tạo & set thuộc tính (vmId, userId, price, startedAt, RUNNING)
        SessionEntity-->>Listener: 77. Trả về đối tượng session
        Listener->>SessionRepo: 78. save(session)
        SessionRepo-->>Listener: 79. Trả về VmUsageSession đã lưu
        Listener->>VmRepo: 80. save(virtualMachine [ACTIVE])
        VmRepo-->>Listener: 81. Trả về VirtualMachine đã lưu
        Listener->>SSE: 82. sendEvent("/vm-list/{userId}", true)
        SSE-->>Listener: 83. Trả về void
        SSE-->>UI: 84. Đẩy sự kiện SSE cập nhật giao diện VM = ACTIVE
    end
```

*Hình 3.26. Biểu đồ tuần tự chức năng Khởi tạo máy ảo*

---

#### b) Chức năng Nạp tiền vào ví & xử lý Webhook PayOS (Top-up Wallet)

*Kịch bản:*
1. Tại giao diện `BillingPage.tsx`, người dùng nhấn nút **Nạp tiền**.
2. Hộp thoại `TopupDialog.tsx` hiện lên.
3. Người dùng nhập số tiền muốn nạp (tối thiểu 2.000 VNĐ) và nhấn nút tạo mã thanh toán.
4. Lớp giao diện `TopupDialog.tsx` gọi API `POST /api/billing/v1/topup` đi qua lớp `SecurityFilter`.
5. Lớp `SecurityFilter` gọi lớp `AuthService` thực hiện hàm `checkToken(token)` để xác thực người dùng.
6. Lớp `AuthService` trả về `UserSessionResponse` hợp lệ cho lớp `SecurityFilter`.
7. Lớp `SecurityFilter` chuyển tiếp yêu cầu đến lớp `BillingController` thực hiện hàm `createTopupOrder()`.
8. Lớp `BillingController` gọi lớp `PayOSService` thực hiện hàm `createTopupLink()`.
9. Lớp `PayOSService` sinh mã `orderCode`, khởi tạo đối tượng `TopupOrder` trạng thái `PENDING` và gọi lớp `TopupOrderRepository` thực hiện hàm `save()`.
10. Lớp `TopupOrderRepository` trả về đối tượng `TopupOrder` đã lưu cho lớp `PayOSService`.
11. Lớp `PayOSService` gọi cổng thanh toán `PayOS` thực hiện hàm `paymentRequests().create()` để tạo đường dẫn thanh toán và mã VietQR.
12. `PayOS` trả về đối tượng `CreatePaymentLinkResponse` (chứa `checkoutUrl`, `qrCode`) cho lớp `PayOSService`.
13. Lớp `PayOSService` cập nhật `checkoutUrl`, `qrCode` và gọi lớp `TopupOrderRepository` thực hiện hàm `save()`.
14. Lớp `TopupOrderRepository` trả về đối tượng `TopupOrder` đã cập nhật cho lớp `PayOSService`.
15. Lớp `PayOSService` trả về đối tượng `TopupOrder` cho lớp `BillingController`.
16. Lớp `BillingController` trả về `CommonResult.success(order)` qua `SecurityFilter` về cho lớp giao diện `TopupDialog.tsx`.
17. Lớp giao diện `TopupDialog.tsx` hiển thị mã VietQR cho người dùng quét chuyển khoản.
18. Người dùng thực hiện chuyển khoản thành công qua ứng dụng ngân hàng.
19. Cổng thanh toán `PayOS` gửi Webhook `POST /api/billing/v1/webhook/payos` đến lớp `BillingController` thực hiện hàm `handlePayOSWebhook()`.
20. Lớp `BillingController` gọi lớp `PayOSService` thực hiện hàm `processWebhook()`.
21. Lớp `PayOSService` xác thực chữ ký HMAC với SDK `PayOS` và gọi lớp `TopupOrderRepository` thực hiện hàm `findByOrderCode()`.
22. Lớp `TopupOrderRepository` trả về đối tượng `TopupOrder` đang ở trạng thái `PENDING` cho lớp `PayOSService`.
23. Lớp `PayOSService` gọi lớp `WalletService` thực hiện hàm `creditFundsWithRetry()` (có `@Retryable` chống xung đột Optimistic Locking).
24. Lớp `WalletService` gọi lớp `UserWalletRepository` thực hiện hàm `findByUserId()` và `save()` để cộng số dư mới vào ví.
25. Lớp `UserWalletRepository` trả về đối tượng `UserWallet` đã cập nhật cho lớp `WalletService`.
26. Lớp `WalletService` gọi lớp `WalletTransactionRepository` thực hiện hàm `save()` để lưu lịch sử biến động số dư.
27. Lớp `WalletTransactionRepository` trả về đối tượng `WalletTransaction` đã lưu cho lớp `WalletService`.
28. Lớp `WalletService` trả về đối tượng `UserWallet` cho lớp `PayOSService`.
29. Lớp `PayOSService` cập nhật `orderStatus = SUCCESS`, `paidAt` và gọi `TopupOrderRepository.save()`.
30. Lớp `TopupOrderRepository` trả về đối tượng `TopupOrder` đã cập nhật cho lớp `PayOSService`.
31. Lớp `PayOSService` gọi lớp `SseService` thực hiện hàm `sendEvent()` đẩy thông báo nạp tiền thành công về `TopupDialog.tsx`.
32. Lớp `PayOSService` trả về `void` cho lớp `BillingController`.
33. Lớp `BillingController` trả về phản hồi `200 OK (error: 0)` cho `PayOS`.
34. Lớp giao diện `TopupDialog.tsx` đóng hộp thoại và cập nhật số dư ví mới trên `BillingPage.tsx`.

```mermaid
sequenceDiagram
    actor User as Người dùng
    participant UI as TopupDialog.tsx
    participant Filter as SecurityFilter
    participant Auth as AuthService
    participant Ctrl as BillingController
    participant PaySvc as PayOSService
    participant OrderRepo as TopupOrderRepository
    participant PayOS as PayOS Gateway
    participant WalletSvc as WalletService
    participant WalletRepo as UserWalletRepository
    participant TxRepo as WalletTransactionRepository
    participant SSE as SseService

    User->>UI: 1-3. Mở TopupDialog, nhập số tiền & nhấn Tạo QR
    UI->>Filter: 4. POST /api/billing/v1/topup (Bearer JWT)
    Filter->>Auth: 5. checkToken(token)
    Auth-->>Filter: 6. Trả về UserSessionResponse
    Filter->>Ctrl: 7. createTopupOrder(TopupRequest)
    Ctrl->>PaySvc: 8. createTopupLink(userId, amount, desc)
    PaySvc->>OrderRepo: 9. save(TopupOrder [PENDING])
    OrderRepo-->>PaySvc: 10. Trả về TopupOrder
    PaySvc->>PayOS: 11. paymentRequests().create(request)
    PayOS-->>PaySvc: 12. Trả về checkoutUrl, qrCode
    PaySvc->>OrderRepo: 13. save(TopupOrder + checkoutUrl + qrCode)
    OrderRepo-->>PaySvc: 14. Trả về TopupOrder đã cập nhật
    PaySvc-->>Ctrl: 15. Trả về TopupOrder
    Ctrl-->>UI: 16. Trả về CommonResult.success(order)
    UI-->>User: 17. Hiển thị mã VietQR

    User->>PayOS: 18. Quét mã QR & chuyển khoản ngân hàng
    PayOS->>Ctrl: 19. POST /api/billing/v1/webhook/payos (Webhook)
    Ctrl->>PaySvc: 20. processWebhook(webhook)
    PaySvc->>OrderRepo: 21. Xác thực HMAC & findByOrderCode(orderCode)
    OrderRepo-->>PaySvc: 22. Trả về TopupOrder [PENDING]
    PaySvc->>WalletSvc: 23. creditFundsWithRetry(userId, amount, refId)
    WalletSvc->>WalletRepo: 24. findByUserId() & save(UserWallet + amount)
    WalletRepo-->>WalletSvc: 25. Trả về UserWallet đã cập nhật
    WalletSvc->>TxRepo: 26. save(WalletTransaction)
    TxRepo-->>WalletSvc: 27. Trả về WalletTransaction
    WalletSvc-->>PaySvc: 28. Trả về UserWallet
    PaySvc->>OrderRepo: 29. save(TopupOrder [SUCCESS, paidAt])
    OrderRepo-->>PaySvc: 30. Trả về TopupOrder
    PaySvc->>SSE: 31. sendEvent(userId, TOPUP_SUCCESS)
    PaySvc-->>Ctrl: 32. Trả về void
    Ctrl-->>PayOS: 33. Trả về 200 OK (error: 0)
    SSE-->>UI: 34. Cập nhật số dư ví & hiển thị nạp tiền thành công
```

*Hình 3.27. Biểu đồ tuần tự chức năng Nạp tiền vào ví & xử lý Webhook PayOS*

---

#### c) Chức năng Áp dụng tường lửa cho máy ảo (Apply Firewall)

*Kịch bản:*
1. Tại màn hình chi tiết máy ảo `VirtualMachineDetail.tsx` → tab `FirewallTab.tsx`, người dùng chọn một bộ tường lửa và nhấn nút **Áp dụng (Apply)**.
2. Lớp giao diện `FirewallTab.tsx` gọi API `POST /api/firewall/v1/attach` đi qua lớp `SecurityFilter`.
3. Lớp `SecurityFilter` gọi lớp `AuthService` thực hiện hàm `checkToken(token)` để xác thực phiên làm việc.
4. Lớp `AuthService` trả về đối tượng `UserSessionResponse` hợp lệ cho lớp `SecurityFilter`.
5. Lớp `SecurityFilter` chuyển tiếp yêu cầu đến lớp `FirewallController` thực hiện hàm `attach(firewallId, vmId)`.
6. Lớp `FirewallController` gọi lớp `FirewallApplyRuleService` thực hiện hàm `apply(vmId, firewallId)`.
7. Lớp `FirewallApplyRuleService` gọi lớp `FirewallApplyRuleRepository` thực hiện hàm `existsByVmId(vmId)` để kiểm tra máy ảo đã được gắn tường lửa nào chưa.
8. Lớp `FirewallApplyRuleRepository` trả về `false` cho lớp `FirewallApplyRuleService`.
9. Lớp `FirewallApplyRuleService` gọi hàm nội bộ `refresh(vmId, firewallId)` và gọi lớp `VirtualMachineRepository` thực hiện hàm `findOneById(vmId)`.
10. Lớp `VirtualMachineRepository` trả về đối tượng `VirtualMachineResponse` cho lớp `FirewallApplyRuleService`.
11. Lớp `FirewallApplyRuleService` gọi lần lượt `SubnetRepository.findById()`, `NetworkRepository.findById()` và `RouterRepository.findByNetworkId()` để xác định network namespace của Router.
12. Các lớp Repository trả về đối tượng `Subnet`, `Network`, `Router` cho lớp `FirewallApplyRuleService`.
13. Lớp `FirewallApplyRuleService` gọi lớp `PortRepository` thực hiện hàm `findAllByKeyword(vmId, VM_INSTANCE)` để lấy danh sách địa chỉ IP của máy ảo.
14. Lớp `PortRepository` trả về danh sách `PortResponse` cho lớp `FirewallApplyRuleService`.
15. Lớp `FirewallApplyRuleService` gọi lớp `FirewallRuleRepository` thực hiện hàm `findAllByFirewallId(firewallId)` để lấy danh sách quy tắc lọc gói tin và sắp xếp theo `priority`.
16. Lớp `FirewallRuleRepository` trả về danh sách `FirewallRule` cho lớp `FirewallApplyRuleService`.
17. Lớp `FirewallApplyRuleService` gọi hàm `buildVmChainRule()` biên dịch toàn bộ quy tắc thành chuỗi lệnh `ipset` và `iptables` trong namespace Router (`ip netns exec <routerInstance>`).
18. Lớp `FirewallApplyRuleService` gọi lớp `ServerRepository` thực hiện hàm `findAllByKeyword(COMPUTE, ACTIVE)` để lấy danh sách Compute Server.
19. Lớp `ServerRepository` trả về danh sách `Server` cho lớp `FirewallApplyRuleService`.
20. Bắt đầu vòng lặp với từng Compute Server, lớp `FirewallApplyRuleService` gọi lớp `SshService` thực hiện hàm `executeCommand(node, fullCommand)` để thực thi lệnh `ipset`/`iptables` trên `ComputeServer`.
21. `ComputeServer` thực thi xong và trả về kết quả cho lớp `SshService`.
22. Lớp `SshService` trả về kết quả cho lớp `FirewallApplyRuleService`, kết thúc vòng lặp khi hết danh sách Server.
23. Lớp `FirewallApplyRuleService` gọi lớp thực thể `FirewallApplyRule` để khởi tạo và gán các thuộc tính (`firewallId`, `vmId`).
24. Lớp thực thể `FirewallApplyRule` trả về đối tượng `applyRule` cho lớp `FirewallApplyRuleService`.
25. Lớp `FirewallApplyRuleService` gọi lớp `FirewallApplyRuleRepository` thực hiện hàm `save(applyRule)`.
26. Lớp `FirewallApplyRuleRepository` trả về đối tượng `FirewallApplyRule` đã lưu cho lớp `FirewallApplyRuleService`.
27. Lớp `FirewallApplyRuleService` trả về `void` cho lớp `FirewallController`.
28. Lớp `FirewallController` trả về `CommonResult.success(true)` qua `SecurityFilter` về cho lớp giao diện `FirewallTab.tsx`.
29. Lớp giao diện `FirewallTab.tsx` hiển thị thông báo áp dụng tường lửa thành công cho người dùng.

```mermaid
sequenceDiagram
    actor User as Người dùng
    participant UI as FirewallTab.tsx
    participant Filter as SecurityFilter
    participant Auth as AuthService
    participant Ctrl as FirewallController
    participant Svc as FirewallApplyRuleService
    participant ApplyRepo as FirewallApplyRuleRepository
    participant VmRepo as VirtualMachineRepository
    participant NetRepo as Subnet / Network / RouterRepo
    participant PortRepo as PortRepository
    participant RuleRepo as FirewallRuleRepository
    participant ServerRepo as ServerRepository
    participant SSH as SshService
    participant Node as ComputeServer (iptables)
    participant ApplyEntity as FirewallApplyRule

    User->>UI: 1. Chọn Firewall & nhấn Áp dụng
    UI->>Filter: 2. POST /api/firewall/v1/attach?firewallId&vmId
    Filter->>Auth: 3. checkToken(token)
    Auth-->>Filter: 4. Trả về UserSessionResponse
    Filter->>Ctrl: 5. attach(firewallId, vmId)
    Ctrl->>Svc: 6. apply(vmId, firewallId)
    Svc->>ApplyRepo: 7. existsByVmId(vmId)
    ApplyRepo-->>Svc: 8. Trả về false
    Svc->>VmRepo: 9. findOneById(vmId)
    VmRepo-->>Svc: 10. Trả về VirtualMachineResponse
    Svc->>NetRepo: 11. findById(subnetId), findById(netId), findByNetworkId(netId)
    NetRepo-->>Svc: 12. Trả về Subnet, Network, Router
    Svc->>PortRepo: 13. findAllByKeyword(vmId, VM_INSTANCE)
    PortRepo-->>Svc: 14. Trả về List<PortResponse> (IPs của VM)
    Svc->>RuleRepo: 15. findAllByFirewallId(firewallId)
    RuleRepo-->>Svc: 16. Trả về List<FirewallRule>
    Svc->>Svc: 17. buildVmChainRule() biên dịch chuỗi lệnh ipset/iptables
    Svc->>ServerRepo: 18. findAllByKeyword(COMPUTE, ACTIVE)
    ServerRepo-->>Svc: 19. Trả về List<Server>
    loop Với mỗi Compute Server
        Svc->>SSH: 20. executeCommand(node, fullCommand)
        SSH->>Node: Thực thi ip netns exec ... ipset / iptables
        Node-->>SSH: 21. Trả về kết quả thực thi
        SSH-->>Svc: 22. Trả về OK
    end
    Svc->>ApplyEntity: 23. Khởi tạo & set thuộc tính (firewallId, vmId)
    ApplyEntity-->>Svc: 24. Trả về đối tượng applyRule
    Svc->>ApplyRepo: 25. save(applyRule)
    ApplyRepo-->>Svc: 26. Trả về FirewallApplyRule đã lưu
    Svc-->>Ctrl: 27. Trả về void
    Ctrl-->>UI: 28. Trả về CommonResult.success(true)
    UI-->>User: 29. Hiển thị áp dụng tường lửa thành công
```

*Hình 3.28. Biểu đồ tuần tự chức năng Áp dụng tường lửa cho máy ảo*

---

#### d) Chức năng Tạo & khôi phục bản sao lưu máy ảo (Snapshot Create & Revert)

*Kịch bản:*
1. Tại tab `SnapshotTab.tsx`, người dùng nhấn nút tạo bản sao lưu để mở hộp thoại `SnapshotFormDialog.tsx`, nhập tên, mô tả và nhấn **Tạo**.
2. Lớp giao diện `SnapshotFormDialog.tsx` gọi API `POST /api/snapshot/v1` đi qua lớp `SecurityFilter`.
3. Lớp `SecurityFilter` gọi lớp `AuthService` thực hiện hàm `checkToken(token)` và nhận về `UserSessionResponse` hợp lệ.
4. Lớp `SecurityFilter` chuyển tiếp yêu cầu đến lớp `SnapshotController` thực hiện hàm `create()`.
5. Lớp `SnapshotController` gọi lớp `SnapshotService` thực hiện hàm `create()`.
6. Lớp `SnapshotService` gọi lớp `VirtualMachineRepository` thực hiện hàm `findByIdAndStatus()` để kiểm tra máy ảo đang `ACTIVE`.
7. Lớp `VirtualMachineRepository` trả về đối tượng `VirtualMachine` cho lớp `SnapshotService`.
8. Lớp `SnapshotService` khởi tạo đối tượng `Snapshot` và gọi lớp `SnapshotRepository` thực hiện hàm `save()`.
9. Lớp `SnapshotRepository` trả về đối tượng `Snapshot` đã lưu cho lớp `SnapshotService`.
10. Lớp `SnapshotService` phát sự kiện `SnapshotEvent(action = CREATE)` tới lớp `SnapshotListener`.
11. Lớp `SnapshotService` trả về `snapshotId` cho lớp `SnapshotController`.
12. Lớp `SnapshotController` trả về `CommonResult.success(snapshotId)` về lớp giao diện `SnapshotFormDialog.tsx` để thông báo cho người dùng.
13. Lớp `SnapshotListener` chạy bất đồng bộ hàm `listen(event)`, gọi `ServerRepository.findOneByIdAndStatus()` để lấy thông tin Compute Server.
14. Lớp `ServerRepository` trả về đối tượng `ServerResponse` cho lớp `SnapshotListener`.
15. Lớp `SnapshotListener` gọi lớp `SnapshotAgent` thực hiện hàm `create()`.
16. Lớp `SnapshotAgent` gọi `SshService.executeCommand()` chạy lệnh `rbd snap create <image>@<snapshotId>` trên `ComputeServer`.
17. `ComputeServer` thực thi xong và trả về kết quả thành công cho lớp `SnapshotAgent`.
18. Khi cần khôi phục máy ảo, người dùng chọn bản sao lưu trên `SnapshotTab.tsx` và nhấn **Khôi phục (Revert)**.
19. Lớp giao diện `SnapshotTab.tsx` gọi API `GET /api/snapshot/v1/{id}/revert` qua `SecurityFilter` đến `SnapshotController.revert()`.
20. Lớp `SnapshotController` gọi `SnapshotService.revert(id)`, kiểm tra `Snapshot` trong `SnapshotRepository` và phát sự kiện `SnapshotEvent(action = REVERT)` tới lớp `SnapshotListener`.
21. Lớp `SnapshotController` trả về `CommonResult.success(null)` cho giao diện `SnapshotTab.tsx`.
22. Lớp `SnapshotListener` chạy bất đồng bộ, gọi lớp `SnapshotAgent` thực hiện hàm `revert()`.
23. Lớp `SnapshotAgent` gọi `SshService.executeCommand()` thực thi tuần tự `virsh destroy`, `rbd snap rollback` và `virsh start` trên `ComputeServer`.
24. `ComputeServer` hoàn tất khôi phục và trả về kết quả cho lớp `SnapshotAgent`.

```mermaid
sequenceDiagram
    actor User as Người dùng
    participant UI as SnapshotTab / Dialog
    participant Filter as SecurityFilter
    participant Ctrl as SnapshotController
    participant Svc as SnapshotService
    participant VmRepo as VirtualMachineRepository
    participant SnapRepo as SnapshotRepository
    participant Listener as SnapshotListener
    participant ServerRepo as ServerRepository
    participant Agent as SnapshotAgent
    participant Node as ComputeServer (Ceph/KVM)

    User->>UI: 1. Nhập tên Snapshot & nhấn Tạo
    UI->>Filter: 2-3. POST /api/snapshot/v1 (Xác thực JWT)
    Filter->>Ctrl: 4. create(SnapshotCreateRequest)
    Ctrl->>Svc: 5. create(req)
    Svc->>VmRepo: 6. findByIdAndStatus(vmId, ACTIVE)
    VmRepo-->>Svc: 7. Trả về VirtualMachine
    Svc->>SnapRepo: 8. save(Snapshot)
    SnapRepo-->>Svc: 9. Trả về Snapshot đã lưu
    Svc--)Listener: 10. publishEvent(SnapshotEvent [CREATE])
    Svc-->>Ctrl: 11. Trả về snapshotId
    Ctrl-->>UI: 12. Trả về CommonResult.success(snapshotId)

    rect rgb(224, 242, 254)
        Note over Listener,Node: Xử lý bất đồng bộ Tạo Snapshot (@Async)
        Listener->>ServerRepo: 13. findOneByIdAndStatus(serverId, ACTIVE)
        ServerRepo-->>Listener: 14. Trả về ServerResponse
        Listener->>Agent: 15. create(node, fromImage, snapshotId)
        Agent->>Node: 16. SSH: rbd snap create {image}@{snapshotId}
        Node-->>Agent: 17. Trả về thành công
    end

    User->>UI: 18. Chọn Snapshot & nhấn Khôi phục (Revert)
    UI->>Filter: 19. GET /api/snapshot/v1/{id}/revert
    Filter->>Ctrl: revert(id)
    Ctrl->>Svc: 20. revert(id) & publishEvent(SnapshotEvent [REVERT])
    Svc--)Listener: SnapshotEvent [REVERT]
    Ctrl-->>UI: 21. Trả về CommonResult.success(null)

    rect rgb(224, 242, 254)
        Note over Listener,Node: Xử lý bất đồng bộ Khôi phục Snapshot (@Async)
        Listener->>Agent: 22. revert(node, fromImage, snapshotId)
        Agent->>Node: 23. SSH: virsh destroy -> rbd snap rollback -> virsh start
        Node-->>Agent: 24. Trả về khôi phục thành công
    end
```

*Hình 3.29. Biểu đồ tuần tự chức năng Tạo & khôi phục bản sao lưu máy ảo*

---

#### e) Chức năng Gắn ổ cứng cho máy ảo (Attach Volume)

*Kịch bản:*
1. Tại tab `BlockStorageTab.tsx`, người dùng nhấn nút gắn ổ đĩa để mở hộp thoại `AttachVolumeDialog.tsx`, chọn ổ đĩa ở trạng thái `AVAILABLE` và nhấn **Gắn (Attach)**.
2. Lớp giao diện `AttachVolumeDialog.tsx` gọi API `POST /api/volume/v1/attach` đi qua lớp `SecurityFilter`.
3. Lớp `SecurityFilter` gọi lớp `AuthService` thực hiện hàm `checkToken(token)` để xác thực phiên đăng nhập.
4. Lớp `AuthService` trả về đối tượng `UserSessionResponse` hợp lệ cho lớp `SecurityFilter`.
5. Lớp `SecurityFilter` chuyển tiếp yêu cầu đến lớp `VolumeController` thực hiện hàm `attach(request)`.
6. Lớp `VolumeController` gọi lớp `VolumeService` thực hiện hàm `attach(request)`.
7. Lớp `VolumeService` gọi lớp `VolumeRepository` thực hiện hàm `findById(request.getId())` để lấy thông tin ổ đĩa và kiểm tra trạng thái chưa phải `IN_USE`.
8. Lớp `VolumeRepository` trả về đối tượng `Volume` trạng thái `AVAILABLE` cho lớp `VolumeService`.
9. Lớp `VolumeService` gọi lớp thực thể `Volume` để gán thuộc tính `virtualMachineId = request.getVmId()` và chuyển `status = IN_USE`.
10. Lớp thực thể `Volume` trả về đối tượng `volume` cho lớp `VolumeService`.
11. Lớp `VolumeService` gọi lớp `VolumeRepository` thực hiện hàm `save(volume)` để cập nhật trạng thái ổ đĩa vào cơ sở dữ liệu.
12. Lớp `VolumeRepository` trả về đối tượng `Volume` đã lưu cho lớp `VolumeService`.
13. Lớp `VolumeService` gọi lớp `VirtualMachineRepository` thực hiện hàm `findOneById(request.getVmId())` để lấy thông tin máy ảo và `ComputeServer`.
14. Lớp `VirtualMachineRepository` trả về đối tượng `VirtualMachineResponse` cho lớp `VolumeService`.
15. Lớp `VolumeService` gọi lớp `VolumeEvent` để khởi tạo và đóng gói dữ liệu sự kiện (`volumeId`, `action = 1`).
16. Lớp `VolumeEvent` trả về đối tượng `event` cho lớp `VolumeService`.
17. Lớp `VolumeService` gọi lớp `VolumeAgent` thực hiện hàm `attach(node, vmId, volume.getImage(), event)`.
18. Lớp `VolumeAgent` gọi lớp `SshService` thực hiện hàm `executeScript()` đẩy và chạy kịch bản `attach-disk.sh` (`virsh attach-device`) trên `ComputeServer`.
19. `ComputeServer` gắn ổ đĩa Ceph RBD vào máy ảo KVM và trả về kết quả thành công cho lớp `SshService`.
20. Lớp `SshService` trả về kết quả thực thi cho lớp `VolumeAgent`.
21. Lớp `VolumeAgent` trả về kết quả cho lớp `VolumeService`.
22. Lớp `VolumeService` trả về `void` cho lớp `VolumeController`.
23. Lớp `VolumeController` trả về `CommonResult.success(null)` qua `SecurityFilter` về cho lớp giao diện `AttachVolumeDialog.tsx`.
24. Lớp giao diện `AttachVolumeDialog.tsx` đóng hộp thoại và làm mới danh sách ổ đĩa trên `BlockStorageTab.tsx`.

```mermaid
sequenceDiagram
    actor User as Người dùng
    participant UI as AttachVolumeDialog.tsx
    participant Filter as SecurityFilter
    participant Auth as AuthService
    participant Ctrl as VolumeController
    participant Svc as VolumeService
    participant VolRepo as VolumeRepository
    participant VolEntity as Volume
    participant VmRepo as VirtualMachineRepository
    participant VolEvent as VolumeEvent
    participant Agent as VolumeAgent
    participant SSH as SshService
    participant Node as ComputeServer (KVM/Ceph)

    User->>UI: 1. Chọn Volume sẵn có & nhấn Gắn vào VM
    UI->>Filter: 2. POST /api/volume/v1/attach (Bearer JWT)
    Filter->>Auth: 3. checkToken(token)
    Auth-->>Filter: 4. Trả về UserSessionResponse
    Filter->>Ctrl: 5. attach(AttachVolumeRequest)
    Ctrl->>Svc: 6. attach(request)
    Svc->>VolRepo: 7. findById(request.getId())
    VolRepo-->>Svc: 8. Trả về Volume [AVAILABLE]
    Svc->>VolEntity: 9. setVirtualMachineId(vmId) & setStatus(IN_USE)
    VolEntity-->>Svc: 10. Trả về đối tượng volume
    Svc->>VolRepo: 11. save(volume)
    VolRepo-->>Svc: 12. Trả về Volume đã lưu
    Svc->>VmRepo: 13. findOneById(request.getVmId())
    VmRepo-->>Svc: 14. Trả về VirtualMachineResponse (kèm Server)
    Svc->>VolEvent: 15. builder().volumeId(id).action(1).build()
    VolEvent-->>Svc: 16. Trả về đối tượng event
    Svc->>Agent: 17. attach(node, vmId, volume.getImage(), event)
    Agent->>SSH: 18. executeScript(node, attach-disk.sh, params)
    SSH->>Node: Thực thi virsh attach-device (Ceph RBD)
    Node-->>SSH: 19. Trả về gắn ổ đĩa thành công
    SSH-->>Agent: 20. Trả về kết quả thực thi
    Agent-->>Svc: 21. Trả về OK
    Svc-->>Ctrl: 22. Trả về void
    Ctrl-->>UI: 23. Trả về CommonResult.success(null)
    UI-->>User: 24. Đóng hộp thoại & làm mới BlockStorageTab
```

*Hình 3.30. Biểu đồ tuần tự chức năng Gắn ổ cứng cho máy ảo*

---

#### f) Chức năng Cấu hình chuyển tiếp cổng trên máy ảo (Port Forwarding)

*Kịch bản:*
1. Tại tab `PortForwardingTab.tsx`, người dùng nhập cổng máy ảo (`vmPort`), cổng công khai (`serverPort`), tùy chọn `isHttp` kèm tiền tố tên miền (`prefixDomain`) và nhấn **Tạo**.
2. Lớp giao diện `PortForwardingTab.tsx` gọi API `POST /api/port-forwarding/v1` đi qua lớp `SecurityFilter`.
3. Lớp `SecurityFilter` gọi lớp `AuthService` thực hiện hàm `checkToken(token)` để xác thực phiên làm việc.
4. Lớp `AuthService` trả về đối tượng `UserSessionResponse` hợp lệ cho lớp `SecurityFilter`.
5. Lớp `SecurityFilter` chuyển tiếp yêu cầu đến lớp `PortForwardingController` thực hiện hàm `create(req)`.
6. Lớp `PortForwardingController` gọi lớp `PortForwardingService` thực hiện hàm `create(req)`.
7. Lớp `PortForwardingService` gọi lớp `VirtualMachineRepository` thực hiện hàm `findOneById(req.getVmId())` để lấy thông tin máy ảo và `ComputeServer`.
8. Lớp `VirtualMachineRepository` trả về đối tượng `VirtualMachineResponse` cho lớp `PortForwardingService`.
9. Lớp `PortForwardingService` gọi lớp `PortForwardingRepository` thực hiện hàm `findOneByKeyword()` để kiểm tra trùng `serverPort` trên `ComputeServer` và kiểm tra trùng `prefixDomain` (nếu `isHttp = true`).
10. Lớp `PortForwardingRepository` trả về `Optional.empty()` (hợp lệ) cho lớp `PortForwardingService`.
11. Lớp `PortForwardingService` gọi lớp thực thể `PortForwarding` để khởi tạo và gán các thuộc tính (`serverPort`, `vmPort`, `vmId`, `computeServerId`, `isHttp`, `status = CREATING`, `name`, `prefixDomain`).
12. Lớp thực thể `PortForwarding` trả về đối tượng `portForwarding` cho lớp `PortForwardingService`.
13. Lớp `PortForwardingService` gọi lớp `PortForwardingEvent` để khởi tạo và đóng gói dữ liệu sự kiện (`portForwardingId`, `isDelete = 0`).
14. Lớp `PortForwardingEvent` trả về đối tượng `event` cho lớp `PortForwardingService`.
15. Lớp `PortForwardingService` gọi hàm `publishEvent(event)` phát sự kiện bất đồng bộ tới lớp `PortForwardingListener`.
16. Lớp `PortForwardingService` gọi lớp `PortForwardingRepository` thực hiện hàm `save(portForwarding)`.
17. Lớp `PortForwardingRepository` trả về đối tượng `PortForwarding` đã lưu cho lớp `PortForwardingService`.
18. Lớp `PortForwardingService` trả về đối tượng `PortForwarding` cho lớp `PortForwardingController`.
19. Lớp `PortForwardingController` trả về `CommonResult.success(portForwarding)` qua `SecurityFilter` về cho lớp giao diện `PortForwardingTab.tsx`.
20. Lớp giao diện `PortForwardingTab.tsx` hiển thị luật chuyển tiếp cổng ở trạng thái `CREATING`.
21. Sau khi transaction commit, lớp `PortForwardingListener` nhận sự kiện `PortForwardingEvent` và chạy bất đồng bộ hàm `add(event)`.
22. Lớp `PortForwardingListener` gọi `PortForwardingRepository.findById()` và `VirtualMachineRepository.findOneById()` để lấy thông tin `PortForwarding` và `VirtualMachineResponse`.
23. Các lớp Repository trả về đối tượng `PortForwarding` và `VirtualMachineResponse` cho lớp `PortForwardingListener`.
24. Lớp `PortForwardingListener` gọi lần lượt `RouterRepository.findBySubnetId()`, `PortRepository.findOneByKeyword(NAT)`, `PortRepository.findById(PORT_FORWARDING_ID)`, `SubnetRepository.findById()` và `ServerRepository.findAllByKeyword(ROUTER, ACTIVE)` để lấy thông tin định tuyến và `ExternalRouter`.
25. Các lớp Repository trả về đối tượng `Router`, `Port` (NAT & Forwarding), `Subnet`, `Server` (`ExternalRouter`) cho lớp `PortForwardingListener`.
26. Lớp `PortForwardingListener` gọi lớp `SshService` thực hiện hàm `executeCommand()` trên `ExternalRouter` để cấu hình `iptables DNAT` (và cập nhật file Nginx + `nginx -s reload` nếu `isHttp = true`).
27. `ExternalRouter` thực thi xong và trả về kết quả cho lớp `SshService`, lớp `SshService` trả về cho `PortForwardingListener`.
28. Lớp `PortForwardingListener` gọi lớp `SshService` thực hiện hàm `executeScript()` đẩy và chạy kịch bản `port-forwarding.sh` trên `ComputeServer`.
29. `ComputeServer` thực thi xong và trả về kết quả cho lớp `SshService`, lớp `SshService` trả về cho `PortForwardingListener`.
30. Lớp `PortForwardingListener` gọi lớp thực thể `PortForwarding` để gán `routerId`, `routerPortId`, `externalRouterId` và nhận lại đối tượng `portForwarding`.
31. Nếu `isHttp = true`, lớp `PortForwardingListener` gọi lớp `CloudflareRequest` để khởi tạo bản ghi DNS kiểu `A` (`prefixDomain.appDomain` → `externalRouter.ip`), nhận về `request` và gọi `CloudflareService.createDomain(request)`.
32. Lớp `CloudflareService` trả về kết quả tạo bản ghi DNS thành công cho lớp `PortForwardingListener`.
33. Lớp `PortForwardingListener` gọi lớp `PortForwardingRepository` thực hiện hàm `save(portForwarding)` để lưu thông tin định tuyến đã hoàn tất.
34. Lớp `PortForwardingRepository` trả về đối tượng `PortForwarding` đã lưu cho lớp `PortForwardingListener`.

```mermaid
sequenceDiagram
    actor User as Người dùng
    participant UI as PortForwardingTab.tsx
    participant Filter as SecurityFilter
    participant Auth as AuthService
    participant Ctrl as PortForwardingController
    participant Svc as PortForwardingService
    participant VmRepo as VirtualMachineRepository
    participant PfRepo as PortForwardingRepository
    participant PfEntity as PortForwarding
    participant PfEvent as PortForwardingEvent
    participant Listener as PortForwardingListener
    participant NetRepo as Router / Port / Subnet / ServerRepo
    participant SSH as SshService
    participant Nodes as ExternalRouter & ComputeServer
    participant CF as CloudflareService

    User->>UI: 1. Nhập vmPort, serverPort, isHttp, prefixDomain & nhấn Tạo
    UI->>Filter: 2. POST /api/port-forwarding/v1 (Bearer JWT)
    Filter->>Auth: 3. checkToken(token)
    Auth-->>Filter: 4. Trả về UserSessionResponse
    Filter->>Ctrl: 5. create(PortForwardingRequest)
    Ctrl->>Svc: 6. create(req)
    Svc->>VmRepo: 7. findOneById(req.getVmId())
    VmRepo-->>Svc: 8. Trả về VirtualMachineResponse
    Svc->>PfRepo: 9. findOneByKeyword() kiểm tra trùng serverPort / prefixDomain
    PfRepo-->>Svc: 10. Trả về Optional.empty() (hợp lệ)
    Svc->>PfEntity: 11. Khởi tạo & set thuộc tính (serverPort, vmPort, vmId, isHttp, CREATING)
    PfEntity-->>Svc: 12. Trả về đối tượng portForwarding
    Svc->>PfEvent: 13. Khởi tạo PortForwardingEvent(portForwardingId, isDelete=0)
    PfEvent-->>Svc: 14. Trả về đối tượng event
    Svc--)Listener: 15. publishEvent(event)
    Svc->>PfRepo: 16. save(portForwarding)
    PfRepo-->>Svc: 17. Trả về PortForwarding đã lưu
    Svc-->>Ctrl: 18. Trả về PortForwarding
    Ctrl-->>UI: 19. Trả về CommonResult.success(portForwarding)
    UI-->>User: 20. Hiển thị luật trạng thái CREATING

    rect rgb(224, 242, 254)
        Note over Listener,CF: 21. Xử lý bất đồng bộ add(event) (@Async @TransactionalEventListener)
        Listener->>PfRepo: 22. findById(portForwardingId) & VmRepo.findOneById(vmId)
        PfRepo-->>Listener: 23. Trả về PortForwarding & VirtualMachineResponse
        Listener->>NetRepo: 24. Lấy Router, Port (NAT/Forwarding), Subnet, ExternalRouter
        NetRepo-->>Listener: 25. Trả về thông tin định tuyến
        Listener->>SSH: 26. executeCommand(externalRouter, iptables DNAT + nginx reload)
        SSH->>Nodes: Thực thi lệnh trên ExternalRouter
        Nodes-->>SSH: Trả về thành công
        SSH-->>Listener: 27. Trả về OK
        Listener->>SSH: 28. executeScript(computeServer, port-forwarding.sh, params)
        SSH->>Nodes: Thực thi script trên ComputeServer
        Nodes-->>SSH: Trả về thành công
        SSH-->>Listener: 29. Trả về OK
        Listener->>PfEntity: 30. setRouterId(), setRouterPortId(), setExternalRouterId()
        PfEntity-->>Listener: Trả về đối tượng portForwarding
        opt Nếu isHttp = true
            Listener->>CF: 31. Đóng gói CloudflareRequest & gọi createDomain(request)
            CF-->>Listener: 32. Trả về tạo bản ghi DNS A thành công
        end
        Listener->>PfRepo: 33. save(portForwarding)
        PfRepo-->>Listener: 34. Trả về PortForwarding đã lưu
    end
```

*Hình 3.31. Biểu đồ tuần tự chức năng Cấu hình chuyển tiếp cổng trên máy ảo*

---

#### g) Chức năng Thêm mạng con (gắn cổng mạng) vào máy ảo (Attach Subnet / Port to VM)

*Kịch bản:*
1. Tại màn hình chi tiết máy ảo `VirtualMachineDetail.tsx` → tab `NetworkTab.tsx`, người dùng nhấn nút **Thêm mạng** để mở hộp thoại `AddNetworkDialog.tsx`, chọn `Network` và `Subnet` cần gắn vào máy ảo rồi nhấn **Xác nhận**.
2. Lớp giao diện `AddNetworkDialog.tsx` gọi API `POST /api/port/v1` (với `deviceType = VM_INSTANCE`, `deviceId = vmId`, `subnetId`) đi qua lớp `SecurityFilter`.
3. Lớp `SecurityFilter` gọi lớp `AuthService` thực hiện hàm `checkToken(token)` để xác thực phiên làm việc.
4. Lớp `AuthService` trả về đối tượng `UserSessionResponse` hợp lệ cho lớp `SecurityFilter`.
5. Lớp `SecurityFilter` chuyển tiếp yêu cầu đến lớp `PortController` thực hiện hàm `attach(reqVO)`.
6. Lớp `PortController` kiểm tra `deviceType == VM_INSTANCE` và gọi lớp `PortService` thực hiện hàm `attachNewVMPort(vmId, subnetId)`.
7. Lớp `PortService` gọi lớp `PortRepository` thực hiện hàm `findOneByKeyword()` để kiểm tra máy ảo đã gắn vào Subnet này hay chưa.
8. Lớp `PortRepository` trả về `Optional.empty()` (chưa gắn) cho lớp `PortService`.
9. Lớp `PortService` gọi lớp `SubnetRepository` thực hiện hàm `findById(subnetId)` để lấy thông tin `Subnet`.
10. Lớp `SubnetRepository` trả về đối tượng `Subnet` cho lớp `PortService`.
11. Lớp `PortService` gọi hàm nội bộ `createVMPort(request)` (với `status = CREATING`), sinh `macAddress`, tên giao diện `iface` và duyệt dải IP khả dụng tìm IP trống chưa tồn tại trong `PortRepository`.
12. Lớp `PortService` gọi lớp thực thể `Port` để khởi tạo và gán các thuộc tính (`subnetId`, `deviceId = vmId`, `iface`, `macAddress`, `ip`, `deviceType = VM_INSTANCE`, `portType = NORMAL`, `status = CREATING`).
13. Lớp thực thể `Port` trả về đối tượng `port` cho lớp `PortService`.
14. Lớp `PortService` gọi lớp `PortRepository` thực hiện hàm `save(port)` để lưu cổng mạng mới.
15. Lớp `PortRepository` trả về đối tượng `Port` đã lưu cho lớp `PortService`.
16. Lớp `PortService` gọi `NetworkRepository.findById(networkId)` và `RouterRepository.findByNetworkId(networkId)` để lấy tên mạng Libvirt/OVS và tên Router namespace.
17. Các lớp Repository trả về đối tượng `Network` và `Router` cho lớp `PortService`.
18. Lớp `PortService` gọi lớp `AttachPortEvent` để khởi tạo và đóng gói dữ liệu sự kiện (`portId`, `libvirtNetworkName`, `ovsNetworkName`, `routerName`).
19. Lớp `AttachPortEvent` trả về đối tượng `event` cho lớp `PortService`.
20. Lớp `PortService` gọi hàm `publishEvent(event)` phát sự kiện bất đồng bộ tới lớp `AttachPortListener`.
21. Lớp `PortService` trả về `void` cho lớp `PortController`.
22. Lớp `PortController` trả về `CommonResult.success(null)` qua `SecurityFilter` về cho lớp giao diện `AddNetworkDialog.tsx`.
23. Lớp giao diện `AddNetworkDialog.tsx` đóng hộp thoại và hiển thị cổng mạng mới ở trạng thái `CREATING` trên `NetworkTab.tsx`.
24. Sau khi transaction commit, lớp `AttachPortListener` nhận sự kiện `AttachPortEvent` và chạy bất đồng bộ hàm `listen(event)`.
25. Lớp `AttachPortListener` gọi lớp `PortRepository` thực hiện hàm `findById(event.getPortId())` để lấy đối tượng `Port`.
26. Lớp `PortRepository` trả về đối tượng `Port` cho lớp `AttachPortListener`.
27. Lớp `AttachPortListener` gọi `VirtualMachineRepository.findOneById(vmId)` để lấy thông tin máy ảo cùng `ComputeServer` đang `ACTIVE`.
28. Lớp `VirtualMachineRepository` trả về đối tượng `VirtualMachineResponse` cho lớp `AttachPortListener`.
29. Lớp `AttachPortListener` gọi `PortRepository.findAllByKeyword(vmId, VM_INSTANCE)` để lấy danh sách toàn bộ cổng mạng của máy ảo phục vụ sinh cấu hình mạng nội bộ (`Netplan`/`ifcfg`).
30. Lớp `PortRepository` trả về danh sách `List<PortResponse>` cho lớp `AttachPortListener`.
31. Lớp `AttachPortListener` gọi hàm `reinitVMInstanceNetwork()` ghép chuỗi lệnh `virsh attach-interface --live --config` cùng kịch bản cấu hình IP bên trong máy ảo qua Router namespace.
32. Lớp `AttachPortListener` gọi lớp thực thể `Port` thực hiện hàm `setStatus(ACTIVE)` và nhận lại đối tượng `port`.
33. Lớp `AttachPortListener` gọi lớp `SshService` thực hiện hàm `executeCommand(node, command)` để gắn card mạng nóng và áp dụng cấu hình mạng trên `ComputeServer`.
34. `ComputeServer` thực thi xong và trả về kết quả thành công cho lớp `SshService`.
35. Lớp `SshService` trả về kết quả cho lớp `AttachPortListener`.
36. Lớp `AttachPortListener` gọi lớp `PortRepository` thực hiện hàm `save(port)` để lưu trạng thái `ACTIVE` vào cơ sở dữ liệu.
37. Lớp `PortRepository` trả về đối tượng `Port` đã lưu cho lớp `AttachPortListener`.

```mermaid
sequenceDiagram
    actor User as Người dùng
    participant UI as AddNetworkDialog.tsx
    participant Filter as SecurityFilter
    participant Auth as AuthService
    participant Ctrl as PortController
    participant Svc as PortService
    participant PortRepo as PortRepository
    participant SubnetRepo as SubnetRepository
    participant PortEntity as Port
    participant NetRepo as Network / RouterRepo
    participant Event as AttachPortEvent
    participant Listener as AttachPortListener
    participant VmRepo as VirtualMachineRepository
    participant SSH as SshService
    participant Node as ComputeServer (KVM/OVS)

    User->>UI: 1. Chọn Network & Subnet cần gắn vào VM, nhấn Xác nhận
    UI->>Filter: 2. POST /api/port/v1 (Bearer JWT)
    Filter->>Auth: 3. checkToken(token)
    Auth-->>Filter: 4. Trả về UserSessionResponse
    Filter->>Ctrl: 5. attach(PortCreateRequest)
    Ctrl->>Svc: 6. attachNewVMPort(vmId, subnetId)
    Svc->>PortRepo: 7. findOneByKeyword(subnetId, VM_INSTANCE, vmId)
    PortRepo-->>Svc: 8. Trả về Optional.empty() (chưa gắn)
    Svc->>SubnetRepo: 9. findById(subnetId)
    SubnetRepo-->>Svc: 10. Trả về Subnet
    Svc->>PortRepo: 11. createVMPort() sinh MAC, iface & tìm IP trống
    Svc->>PortEntity: 12. Khởi tạo & set thuộc tính (subnetId, vmId, iface, mac, ip, CREATING)
    PortEntity-->>Svc: 13. Trả về đối tượng port
    Svc->>PortRepo: 14. save(port)
    PortRepo-->>Svc: 15. Trả về Port đã lưu
    Svc->>NetRepo: 16. findById(networkId) & findByNetworkId(networkId)
    NetRepo-->>Svc: 17. Trả về Network & Router
    Svc->>Event: 18. Khởi tạo AttachPortEvent(portId, libvirtNet, ovsNet, routerName)
    Event-->>Svc: 19. Trả về đối tượng event
    Svc--)Listener: 20. publishEvent(event)
    Svc-->>Ctrl: 21. Trả về void
    Ctrl-->>UI: 22. Trả về CommonResult.success(null)
    UI-->>User: 23. Đóng dialog & hiển thị Port trạng thái CREATING

    rect rgb(224, 242, 254)
        Note over Listener,Node: 24. Xử lý bất đồng bộ listen(event) (@Async @TransactionalEventListener)
        Listener->>PortRepo: 25. findById(event.getPortId())
        PortRepo-->>Listener: 26. Trả về Port
        Listener->>VmRepo: 27. findOneById(port.getDeviceId())
        VmRepo-->>Listener: 28. Trả về VirtualMachineResponse (kèm ComputeServer)
        Listener->>PortRepo: 29. findAllByKeyword(vmId, VM_INSTANCE)
        PortRepo-->>Listener: 30. Trả về List<PortResponse>
        Listener->>Listener: 31. Ghép lệnh virsh attach-interface & reinitVMInstanceNetwork()
        Listener->>PortEntity: 32. setStatus(ACTIVE) -> trả về port
        Listener->>SSH: 33. executeCommand(node, virsh + netplan/ifcfg script)
        SSH->>Node: Gắn card mạng nóng & cấu hình IP trong VM
        Node-->>SSH: 34. Trả về thành công
        SSH-->>Listener: 35. Trả về OK
        Listener->>PortRepo: 36. save(port [ACTIVE])
        PortRepo-->>Listener: 37. Trả về Port đã lưu
    end
```

*Hình 3.32. Biểu đồ tuần tự chức năng Thêm mạng con (gắn cổng mạng) vào máy ảo*
