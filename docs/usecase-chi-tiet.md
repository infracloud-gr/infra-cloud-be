#### b) Biểu đồ use case chi tiết một số chức năng

Khi xây dựng hệ thống quản lý hạ tầng đám mây **Infra-Cloud** theo kiến trúc hướng dịch vụ và phân tán (tích hợp Agent điều khiển Libvirt/KVM, Open vSwitch và cổng thanh toán PayOS), các module **"Quản lý máy ảo (VM)"**, **"Quản lý mạng ảo & tường lửa (Network & Firewall)"**, **"Quản lý lưu trữ & bản sao lưu (Volume & Snapshot)"** và **"Quản lý ví & thanh toán (Wallet & Billing)"** được chọn để trình bày chi tiết trong phần phân tích, thiết kế nhằm tập trung vào những chức năng trọng yếu, đại diện cho quy trình cốt lõi của hệ thống IaaS. Đây là các use case thể hiện toàn bộ vòng đời cấp phát, vận hành, bảo mật và tính cước tài nguyên điện toán đám mây của người dùng. Việc tập trung vào các use case chủ chốt này giúp làm nổi bật kiến trúc linh hoạt, tính tự động hóa và khả năng đáp ứng thực tế của hệ thống, đồng thời tránh sa vào những chi tiết phụ trợ không cần thiết.

---

- ***Module Quản lý máy ảo (Virtual Machine)***

```mermaid
flowchart TB
    %% Tác nhân (Actors)
    Member["👤 Thành viên"]
    User["👤 Người dùng (User)"]

    User -->|kế thừa| Member

    subgraph System["Hệ thống quản lý hạ tầng Cloud (Infra-Cloud)"]
        direction TB

        UC_Login(["Đăng nhập"])
        UC_UserLogin(["Người dùng đăng nhập"])
        UC_VMMgmt(["Quản lý máy ảo (VM)"])

        %% Nhánh chính mở rộng từ Quản lý máy ảo
        UC_CreateVM(["Tạo máy ảo"])
        UC_ViewVM(["Xem danh sách & chi tiết máy ảo"])
        UC_OperateVM(["Điều khiển & cấu hình máy ảo"])
        UC_DeleteVM(["Xóa máy ảo"])

        %% Chi tiết của Tạo máy ảo
        UC_SelectSpec(["Chọn cấu hình (Flavor) & ảnh OS"])
        UC_SelectSubnet(["Chọn mạng con (Subnet)"])
        UC_CheckWallet(["Kiểm tra số dư ví"])
        UC_AttachSSH(["Gắn khóa SSH"])

        %% Chi tiết của Điều khiển & cấu hình máy ảo
        UC_Power(["Bật / Tắt máy ảo"])
        UC_UpdateCfg(["Thay đổi cấu hình (CPU/RAM)"])
        UC_RebuildOS(["Cài lại hệ điều hành (Rebuild)"])
        UC_ChangePwd(["Đổi mật khẩu máy ảo"])
        UC_VNC(["Truy cập màn hình điều khiển (VNC)"])

        %% Quan hệ kế thừa & Include đăng nhập
        UC_UserLogin -->|kế thừa| UC_Login
        UC_VMMgmt -.->|"<<Include>>"| UC_UserLogin

        %% Quan hệ Extend mức 1
        UC_CreateVM -.->|"<<Extend>>"| UC_VMMgmt
        UC_ViewVM -.->|"<<Extend>>"| UC_VMMgmt
        UC_OperateVM -.->|"<<Extend>>"| UC_VMMgmt
        UC_DeleteVM -.->|"<<Extend>>"| UC_VMMgmt

        %% Quan hệ mức 2 - Tạo máy ảo
        UC_CreateVM -.->|"<<Include>>"| UC_SelectSpec
        UC_CreateVM -.->|"<<Include>>"| UC_SelectSubnet
        UC_CreateVM -.->|"<<Include>>"| UC_CheckWallet
        UC_AttachSSH -.->|"<<Extend>>"| UC_CreateVM

        %% Quan hệ mức 2 - Điều khiển & cấu hình máy ảo
        UC_Power -.->|"<<Extend>>"| UC_OperateVM
        UC_UpdateCfg -.->|"<<Extend>>"| UC_OperateVM
        UC_RebuildOS -.->|"<<Extend>>"| UC_OperateVM
        UC_ChangePwd -.->|"<<Extend>>"| UC_OperateVM
        UC_VNC -.->|"<<Extend>>"| UC_OperateVM
    end

    Member --- UC_Login
    User --- UC_VMMgmt

    classDef actor fill:#ffffff,stroke:#0369a1,stroke-width:2px,color:#0f172a,font-weight:bold;
    classDef usecase fill:#e0f2fe,stroke:#0284c7,stroke-width:1.5px,color:#0c4a6e;
    classDef systemBox fill:#7dd3fc,stroke:#0369a1,stroke-width:2px,color:#0c4a6e,font-weight:bold;

    class Member,User actor;
    class UC_Login,UC_UserLogin,UC_VMMgmt,UC_CreateVM,UC_ViewVM,UC_OperateVM,UC_DeleteVM,UC_SelectSpec,UC_SelectSubnet,UC_CheckWallet,UC_AttachSSH,UC_Power,UC_UpdateCfg,UC_RebuildOS,UC_ChangePwd,UC_VNC usecase;
    class System systemBox;
```

*Hình 3.2. Biểu đồ use case chi tiết module Quản lý máy ảo (Virtual Machine)*

*Bảng 3.2. Mô tả use case chi tiết module Quản lý máy ảo (Virtual Machine)*

| Mô tả use case |
| :--- |
| - Use case *Đăng nhập* cho phép thành viên hệ thống đăng nhập vào hệ thống. |
| - Use case *Người dùng đăng nhập* cho phép người dùng đăng nhập vào hệ thống. |
| - Use case *Quản lý máy ảo (VM)* cho phép người dùng quản lý vòng đời các máy ảo của mình trên hạ tầng Cloud. |
| - Use case *Tạo máy ảo* cho phép người dùng khởi tạo một máy ảo mới trên cụm máy chủ vật lý. |
| - Use case *Chọn cấu hình (Flavor) & ảnh OS* cho phép người dùng lựa chọn gói tài nguyên (CPU, RAM, ổ đĩa) và ảnh hệ điều hành (Ubuntu, Debian, CentOS,...) khi tạo máy ảo. |
| - Use case *Chọn mạng con (Subnet)* cho phép người dùng chỉ định mạng nội bộ (Subnet) để gán địa chỉ IP cho máy ảo mới. |
| - Use case *Kiểm tra số dư ví* cho phép hệ thống kiểm tra số dư ví của người dùng trước khi cấp phát máy ảo. |
| - Use case *Gắn khóa SSH* cho phép người dùng tùy chọn gắn SSH Key vào máy ảo để đăng nhập bảo mật không cần mật khẩu. |
| - Use case *Xem danh sách & chi tiết máy ảo* cho phép người dùng tìm kiếm, lọc theo trạng thái và xem thông số chi tiết của từng máy ảo. |
| - Use case *Điều khiển & cấu hình máy ảo* cho phép người dùng thực hiện các thao tác vận hành và thay đổi thiết lập trên máy ảo đang tồn tại. |
| - Use case *Bật / Tắt máy ảo* cho phép người dùng khởi động (Turn On) hoặc tắt nguồn (Turn Off) máy ảo. |
| - Use case *Thay đổi cấu hình (CPU/RAM)* cho phép người dùng nâng cấp hoặc điều chỉnh gói cấu hình (Flavor) của máy ảo. |
| - Use case *Cài lại hệ điều hành (Rebuild)* cho phép người dùng cài đặt lại hệ điều hành mới cho máy ảo hiện có. |
| - Use case *Đổi mật khẩu máy ảo* cho phép người dùng thay đổi mật khẩu đăng nhập hệ điều hành bên trong máy ảo. |
| - Use case *Truy cập màn hình điều khiển (VNC)* cho phép người dùng mở phiên giao diện điều khiển trực tiếp máy ảo qua trình duyệt (VNC Console). |
| - Use case *Xóa máy ảo* cho phép người dùng hủy máy ảo và giải phóng toàn bộ tài nguyên liên quan trên máy chủ vật lý. |

---

- ***Module Quản lý mạng ảo & tường lửa (Network & Firewall)***

```mermaid
flowchart TB
    %% Tác nhân (Actors)
    Member["👤 Thành viên"]
    User["👤 Người dùng (User)"]

    User -->|kế thừa| Member

    subgraph System["Hệ thống quản lý hạ tầng Cloud (Infra-Cloud)"]
        direction TB

        UC_Login(["Đăng nhập"])
        UC_UserLogin(["Người dùng đăng nhập"])
        UC_NetFwMgmt(["Quản lý mạng ảo & tường lửa"])

        %% Nhánh chính mức 1
        UC_NetMgmt(["Quản lý mạng ảo (Network & Subnet)"])
        UC_RouteMgmt(["Quản lý định tuyến & chuyển tiếp cổng"])
        UC_FwMgmt(["Quản lý tường lửa (Firewall)"])

        %% Chi tiết Network & Subnet
        UC_CrudNet(["Tạo / sửa / xóa Network"])
        UC_CrudSubnet(["Tạo / sửa / xóa Subnet"])

        %% Chi tiết Định tuyến & Port Forwarding
        UC_CrudRouter(["Tạo / cấu hình / xóa Router (NAT)"])
        UC_PortFwd(["Cấu hình chuyển tiếp cổng (Port Forwarding)"])

        %% Chi tiết Firewall
        UC_CrudFw(["Tạo / sửa / xóa Firewall"])
        UC_FwRule(["Quản lý quy tắc tường lửa (Firewall Rule)"])
        UC_AttachFw(["Gắn / gỡ Firewall vào máy ảo"])

        %% Quan hệ đăng nhập
        UC_UserLogin -->|kế thừa| UC_Login
        UC_NetFwMgmt -.->|"<<Include>>"| UC_UserLogin

        %% Quan hệ Extend mức 1
        UC_NetMgmt -.->|"<<Extend>>"| UC_NetFwMgmt
        UC_RouteMgmt -.->|"<<Extend>>"| UC_NetFwMgmt
        UC_FwMgmt -.->|"<<Extend>>"| UC_NetFwMgmt

        %% Quan hệ mức 2
        UC_CrudNet -.->|"<<Extend>>"| UC_NetMgmt
        UC_CrudSubnet -.->|"<<Extend>>"| UC_NetMgmt

        UC_CrudRouter -.->|"<<Extend>>"| UC_RouteMgmt
        UC_PortFwd -.->|"<<Extend>>"| UC_RouteMgmt

        UC_CrudFw -.->|"<<Extend>>"| UC_FwMgmt
        UC_FwRule -.->|"<<Extend>>"| UC_FwMgmt
        UC_AttachFw -.->|"<<Extend>>"| UC_FwMgmt
    end

    Member --- UC_Login
    User --- UC_NetFwMgmt

    classDef actor fill:#ffffff,stroke:#0369a1,stroke-width:2px,color:#0f172a,font-weight:bold;
    classDef usecase fill:#e0f2fe,stroke:#0284c7,stroke-width:1.5px,color:#0c4a6e;
    classDef systemBox fill:#7dd3fc,stroke:#0369a1,stroke-width:2px,color:#0c4a6e,font-weight:bold;

    class Member,User actor;
    class UC_Login,UC_UserLogin,UC_NetFwMgmt,UC_NetMgmt,UC_RouteMgmt,UC_FwMgmt,UC_CrudNet,UC_CrudSubnet,UC_CrudRouter,UC_PortFwd,UC_CrudFw,UC_FwRule,UC_AttachFw usecase;
    class System systemBox;
```

*Hình 3.3. Biểu đồ use case chi tiết module Quản lý mạng ảo & tường lửa*

*Bảng 3.3. Mô tả use case chi tiết module Quản lý mạng ảo & tường lửa*

| Mô tả use case |
| :--- |
| - Use case *Đăng nhập* cho phép thành viên hệ thống đăng nhập vào hệ thống. |
| - Use case *Người dùng đăng nhập* cho phép người dùng đăng nhập vào hệ thống. |
| - Use case *Quản lý mạng ảo & tường lửa* cho phép người dùng thiết lập và quản lý hạ tầng mạng ảo cùng các chính sách bảo mật cho máy ảo. |
| - Use case *Quản lý mạng ảo (Network & Subnet)* cho phép người dùng quản lý các mạng nội bộ và dải địa chỉ mạng con. |
| - Use case *Tạo / sửa / xóa Network* cho phép người dùng thêm mới, cập nhật thông tin hoặc xóa bỏ mạng ảo (Virtual Network). |
| - Use case *Tạo / sửa / xóa Subnet* cho phép người dùng tạo, chỉnh sửa dải IP/CIDR hoặc xóa mạng con thuộc một Network. |
| - Use case *Quản lý định tuyến & chuyển tiếp cổng* cho phép người dùng cấu hình kết nối ra ngoài Internet và định tuyến lưu lượng vào máy ảo. |
| - Use case *Tạo / cấu hình / xóa Router (NAT)* cho phép người dùng tạo bộ định tuyến ảo, cấu hình NAT và xóa Router khi không còn sử dụng. |
| - Use case *Cấu hình chuyển tiếp cổng (Port Forwarding)* cho phép người dùng thêm hoặc xóa các luật ánh xạ cổng công khai vào cổng nội bộ của máy ảo. |
| - Use case *Quản lý tường lửa (Firewall)* cho phép người dùng kiểm soát lưu lượng mạng ra/vào các máy ảo. |
| - Use case *Tạo / sửa / xóa Firewall* cho phép người dùng tạo mới, cập nhật hoặc xóa bộ tường lửa. |
| - Use case *Quản lý quy tắc tường lửa (Firewall Rule)* cho phép người dùng thêm, chỉnh sửa hoặc xóa các quy tắc lọc gói tin (giao thức, cổng, dải IP, hướng lưu lượng) trong Firewall. |
| - Use case *Gắn / gỡ Firewall vào máy ảo* cho phép người dùng áp dụng, làm mới hoặc gỡ bỏ một bộ tường lửa khỏi máy ảo cụ thể. |

---

- ***Module Quản lý lưu trữ & bản sao lưu (Volume & Snapshot)***

```mermaid
flowchart TB
    %% Tác nhân (Actors)
    Member["👤 Thành viên"]
    User["👤 Người dùng (User)"]

    User -->|kế thừa| Member

    subgraph System["Hệ thống quản lý hạ tầng Cloud (Infra-Cloud)"]
        direction TB

        UC_Login(["Đăng nhập"])
        UC_UserLogin(["Người dùng đăng nhập"])
        UC_StorageMgmt(["Quản lý lưu trữ & bản sao lưu"])

        %% Nhánh chính mức 1
        UC_VolMgmt(["Quản lý ổ đĩa (Volume)"])
        UC_SnapMgmt(["Quản lý bản sao lưu (Snapshot)"])

        %% Chi tiết Volume
        UC_CreateVol(["Tạo ổ đĩa mới"])
        UC_AttachVol(["Gắn / gỡ ổ đĩa vào máy ảo"])
        UC_ResizeVol(["Mở rộng dung lượng (Resize)"])
        UC_DeleteVol(["Xóa ổ đĩa"])

        %% Chi tiết Snapshot
        UC_CreateSnap(["Tạo bản sao lưu (Snapshot)"])
        UC_UpdateSnap(["Cập nhật thông tin Snapshot"])
        UC_RevertSnap(["Khôi phục máy ảo từ Snapshot (Revert)"])
        UC_DeleteSnap(["Xóa bản sao lưu"])

        %% Quan hệ đăng nhập
        UC_UserLogin -->|kế thừa| UC_Login
        UC_StorageMgmt -.->|"<<Include>>"| UC_UserLogin

        %% Quan hệ Extend mức 1
        UC_VolMgmt -.->|"<<Extend>>"| UC_StorageMgmt
        UC_SnapMgmt -.->|"<<Extend>>"| UC_StorageMgmt

        %% Quan hệ mức 2 - Volume
        UC_CreateVol -.->|"<<Extend>>"| UC_VolMgmt
        UC_AttachVol -.->|"<<Extend>>"| UC_VolMgmt
        UC_ResizeVol -.->|"<<Extend>>"| UC_VolMgmt
        UC_DeleteVol -.->|"<<Extend>>"| UC_VolMgmt

        %% Quan hệ mức 2 - Snapshot
        UC_CreateSnap -.->|"<<Extend>>"| UC_SnapMgmt
        UC_UpdateSnap -.->|"<<Extend>>"| UC_SnapMgmt
        UC_RevertSnap -.->|"<<Extend>>"| UC_SnapMgmt
        UC_DeleteSnap -.->|"<<Extend>>"| UC_SnapMgmt
    end

    Member --- UC_Login
    User --- UC_StorageMgmt

    classDef actor fill:#ffffff,stroke:#0369a1,stroke-width:2px,color:#0f172a,font-weight:bold;
    classDef usecase fill:#e0f2fe,stroke:#0284c7,stroke-width:1.5px,color:#0c4a6e;
    classDef systemBox fill:#7dd3fc,stroke:#0369a1,stroke-width:2px,color:#0c4a6e,font-weight:bold;

    class Member,User actor;
    class UC_Login,UC_UserLogin,UC_StorageMgmt,UC_VolMgmt,UC_SnapMgmt,UC_CreateVol,UC_AttachVol,UC_ResizeVol,UC_DeleteVol,UC_CreateSnap,UC_UpdateSnap,UC_RevertSnap,UC_DeleteSnap usecase;
    class System systemBox;
```

*Hình 3.4. Biểu đồ use case chi tiết module Quản lý lưu trữ & bản sao lưu*

*Bảng 3.4. Mô tả use case chi tiết module Quản lý lưu trữ & bản sao lưu*

| Mô tả use case |
| :--- |
| - Use case *Đăng nhập* cho phép thành viên hệ thống đăng nhập vào hệ thống. |
| - Use case *Người dùng đăng nhập* cho phép người dùng đăng nhập vào hệ thống. |
| - Use case *Quản lý lưu trữ & bản sao lưu* cho phép người dùng quản lý tài nguyên ổ đĩa dữ liệu và các bản sao lưu trạng thái máy ảo. |
| - Use case *Quản lý ổ đĩa (Volume)* cho phép người dùng thao tác với các ổ đĩa lưu trữ khối (Block Storage). |
| - Use case *Tạo ổ đĩa mới* cho phép người dùng khởi tạo một ổ đĩa dữ liệu với dung lượng mong muốn. |
| - Use case *Gắn / gỡ ổ đĩa vào máy ảo* cho phép người dùng gắn thêm ổ đĩa (Attach) vào máy ảo để lưu trữ dữ liệu hoặc tháo gỡ ổ đĩa (Detach) khỏi máy ảo. |
| - Use case *Mở rộng dung lượng (Resize)* cho phép người dùng tăng dung lượng lưu trữ của ổ đĩa hiện có. |
| - Use case *Xóa ổ đĩa* cho phép người dùng xóa ổ đĩa không còn sử dụng để giải phóng tài nguyên. |
| - Use case *Quản lý bản sao lưu (Snapshot)* cho phép người dùng quản lý các điểm sao lưu của máy ảo. |
| - Use case *Tạo bản sao lưu (Snapshot)* cho phép người dùng chụp lại trạng thái hiện tại của máy ảo để dự phòng. |
| - Use case *Cập nhật thông tin Snapshot* cho phép người dùng chỉnh sửa tên hoặc mô tả của bản sao lưu đã tạo. |
| - Use case *Khôi phục máy ảo từ Snapshot (Revert)* cho phép người dùng đưa máy ảo quay trở lại trạng thái tại thời điểm tạo bản sao lưu. |
| - Use case *Xóa bản sao lưu* cho phép người dùng xóa bỏ bản sao lưu không còn cần thiết. |

---

- ***Module Quản lý ví & thanh toán (Wallet & Billing)***

```mermaid
flowchart TB
    %% Tác nhân (Actors)
    Member["👤 Thành viên"]
    User["👤 Người dùng (User)"]

    User -->|kế thừa| Member

    subgraph System["Hệ thống quản lý hạ tầng Cloud (Infra-Cloud)"]
        direction TB

        UC_Login(["Đăng nhập"])
        UC_UserLogin(["Người dùng đăng nhập"])
        UC_BillingMgmt(["Quản lý ví & thanh toán"])

        %% Nhánh chính mức 1
        UC_ViewWallet(["Xem số dư ví & tốc độ tiêu thụ"])
        UC_Topup(["Nạp tiền vào ví (Top-up)"])
        UC_ViewTx(["Xem lịch sử giao dịch ví"])
        UC_ViewHourly(["Xem lịch sử trừ cước theo giờ"])

        %% Chi tiết Nạp tiền vào ví
        UC_CreateQR(["Tạo lệnh thanh toán VietQR (PayOS)"])
        UC_ConfirmTopup(["Kiểm tra / xác nhận trạng thái nạp tiền"])

        %% Quan hệ đăng nhập
        UC_UserLogin -->|kế thừa| UC_Login
        UC_BillingMgmt -.->|"<<Include>>"| UC_UserLogin

        %% Quan hệ Extend mức 1
        UC_ViewWallet -.->|"<<Extend>>"| UC_BillingMgmt
        UC_Topup -.->|"<<Extend>>"| UC_BillingMgmt
        UC_ViewTx -.->|"<<Extend>>"| UC_BillingMgmt
        UC_ViewHourly -.->|"<<Extend>>"| UC_BillingMgmt

        %% Quan hệ mức 2 - Nạp tiền
        UC_Topup -.->|"<<Include>>"| UC_CreateQR
        UC_ConfirmTopup -.->|"<<Extend>>"| UC_Topup
    end

    Member --- UC_Login
    User --- UC_BillingMgmt

    classDef actor fill:#ffffff,stroke:#0369a1,stroke-width:2px,color:#0f172a,font-weight:bold;
    classDef usecase fill:#e0f2fe,stroke:#0284c7,stroke-width:1.5px,color:#0c4a6e;
    classDef systemBox fill:#7dd3fc,stroke:#0369a1,stroke-width:2px,color:#0c4a6e,font-weight:bold;

    class Member,User actor;
    class UC_Login,UC_UserLogin,UC_BillingMgmt,UC_ViewWallet,UC_Topup,UC_ViewTx,UC_ViewHourly,UC_CreateQR,UC_ConfirmTopup usecase;
    class System systemBox;
```

*Hình 3.5. Biểu đồ use case chi tiết module Quản lý ví & thanh toán*

*Bảng 3.5. Mô tả use case chi tiết module Quản lý ví & thanh toán*

| Mô tả use case |
| :--- |
| - Use case *Đăng nhập* cho phép thành viên hệ thống đăng nhập vào hệ thống. |
| - Use case *Người dùng đăng nhập* cho phép người dùng đăng nhập vào hệ thống. |
| - Use case *Quản lý ví & thanh toán* cho phép người dùng quản lý số dư tài khoản, nạp tiền và theo dõi chi phí sử dụng hạ tầng Cloud. |
| - Use case *Xem số dư ví & tốc độ tiêu thụ* cho phép người dùng kiểm tra số dư hiện tại, chi phí tiêu thụ mỗi giờ (burn rate) và thời gian sử dụng ước tính còn lại. |
| - Use case *Nạp tiền vào ví (Top-up)* cho phép người dùng nạp thêm tiền vào ví điện tử trên hệ thống để duy trì tài nguyên máy ảo. |
| - Use case *Tạo lệnh thanh toán VietQR (PayOS)* cho phép người dùng nhập số tiền nạp và tạo mã QR chuyển khoản tự động thông qua cổng thanh toán PayOS. |
| - Use case *Kiểm tra / xác nhận trạng thái nạp tiền* cho phép người dùng đồng bộ hoặc xác nhận thủ công trạng thái đơn nạp tiền để cập nhật số dư ví. |
| - Use case *Xem lịch sử giao dịch ví* cho phép người dùng tra cứu, lọc và phân trang danh sách các giao dịch nạp tiền và trừ tiền trong ví. |
| - Use case *Xem lịch sử trừ cước theo giờ* cho phép người dùng theo dõi chi tiết các bản ghi tính cước tự động theo từng giờ (Hourly Billing) cho các máy ảo đang chạy. |
