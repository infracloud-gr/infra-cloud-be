## 3.2. Phân tích hệ thống

### 3.2.1. Biểu đồ use case

#### a) Biểu đồ use case tổng quát

```mermaid
flowchart TB
    %% Định nghĩa các Tác nhân (Actors)
    Member["👤 Thành viên"]
    User["👤 Người dùng (User)"]
    Admin["👤 Quản trị viên (Admin)"]

    %% Quan hệ kế thừa (Generalization)
    User -->|kế thừa| Member
    Admin -->|kế thừa| Member

    %% Ranh giới hệ thống (System Boundary)
    subgraph System["Hệ thống quản lý hạ tầng Cloud (Infra-Cloud)"]
        direction TB

        %% Nhóm Use Case chung cho Thành viên
        subgraph CommonUC[" "]
            direction LR
            UC_Login(["Đăng nhập"])
            UC_Register(["Đăng ký"])
            UC_Profile(["Thay đổi thông tin cá nhân"])
            UC_ForgotPwd(["Khôi phục mật khẩu"])
            UC_Dashboard(["Xem bảng điều khiển & giám sát"])
        end

        %% Nhóm Use Case cho Người dùng (User)
        subgraph UserUC[" "]
            direction TB
            UC_VM(["Quản lý máy ảo (VM)"])
            UC_Storage(["Quản lý lưu trữ & bản sao lưu"])
            UC_Network(["Quản lý mạng ảo & định tuyến"])
            UC_Security(["Quản lý bảo mật (Firewall & SSH Key)"])
            UC_Billing(["Quản lý ví & thanh toán"])
            UC_Support(["Gửi yêu cầu hỗ trợ & trò chuyện"])
        end

        %% Nhóm Use Case cho Quản trị viên (Admin)
        subgraph AdminUC[" "]
            direction TB
            UC_UserMgmt(["Quản lý tài khoản người dùng"])
            UC_ServerMgmt(["Quản lý máy chủ vật lý (Server)"])
            UC_CatalogMgmt(["Quản lý cấu hình (Flavor) & ảnh OS"])
            UC_FeatureMgmt(["Quản lý tính năng hệ thống"])
            UC_TicketMgmt(["Quản lý & xử lý yêu cầu hỗ trợ"])
            UC_ReportLog(["Xem báo cáo thống kê & nhật ký hoạt động"])
        end
    end

    %% Liên kết Thành viên -> Use Case chung
    Member --- UC_Login
    Member --- UC_Register
    Member --- UC_Profile
    Member --- UC_ForgotPwd
    Member --- UC_Dashboard

    %% Liên kết Người dùng -> Use Case dịch vụ Cloud
    User --- UC_VM
    User --- UC_Storage
    User --- UC_Network
    User --- UC_Security
    User --- UC_Billing
    User --- UC_Support

    %% Liên kết Quản trị viên -> Use Case quản trị hệ thống
    Admin --- UC_UserMgmt
    Admin --- UC_ServerMgmt
    Admin --- UC_CatalogMgmt
    Admin --- UC_FeatureMgmt
    Admin --- UC_TicketMgmt
    Admin --- UC_ReportLog

    %% Định dạng giao diện giống sơ đồ mẫu
    classDef actor fill:#ffffff,stroke:#0369a1,stroke-width:2px,color:#0f172a,font-weight:bold;
    classDef usecase fill:#e0f2fe,stroke:#0284c7,stroke-width:1.5px,color:#0c4a6e;
    classDef systemBox fill:#7dd3fc,stroke:#0369a1,stroke-width:2px,color:#0c4a6e,font-weight:bold;
    classDef invisible fill:transparent,stroke:transparent;

    class Member,User,Admin actor;
    class UC_Login,UC_Register,UC_Profile,UC_ForgotPwd,UC_Dashboard,UC_VM,UC_Storage,UC_Network,UC_Security,UC_Billing,UC_Support,UC_UserMgmt,UC_ServerMgmt,UC_CatalogMgmt,UC_FeatureMgmt,UC_TicketMgmt,UC_ReportLog usecase;
    class System systemBox;
    class CommonUC,UserUC,AdminUC invisible;
```

*Hình 3.1. Biểu đồ use case tổng quát hệ thống*

*Bảng 3.1. Mô tả use case tổng quát*

| Mô tả các use case |
| :--- |
| - Use case *Đăng nhập* cho phép Thành viên đăng nhập tài khoản vào hệ thống, làm mới phiên (refresh token) và đăng xuất |
| - Use case *Đăng ký* cho phép Thành viên tạo tài khoản mới và kích hoạt tài khoản qua email |
| - Use case *Khôi phục mật khẩu* cho phép Thành viên yêu cầu mã OTP qua email, xác thực OTP và đặt lại mật khẩu mới |
| - Use case *Thay đổi thông tin cá nhân* cho phép Thành viên xem thông tin cá nhân, cập nhật hồ sơ và đổi mật khẩu |
| - Use case *Xem bảng điều khiển & giám sát* cho phép Thành viên theo dõi tổng quan tài nguyên (Dashboard) và các chỉ số hiệu năng (Metric) của hạ tầng |
| - Use case *Quản lý máy ảo (VM)* cho phép Người dùng khởi tạo, bật/tắt, thay đổi cấu hình, cài lại hệ điều hành, đổi mật khẩu, xóa máy ảo và truy cập màn hình điều khiển từ xa (VNC) |
| - Use case *Quản lý lưu trữ & bản sao lưu* cho phép Người dùng tạo, gắn/gỡ, mở rộng ổ đĩa (Volume) và tạo, khôi phục, xóa bản sao lưu (Snapshot) |
| - Use case *Quản lý mạng ảo & định tuyến* cho phép Người dùng tạo và quản lý mạng nội bộ (Network), mạng con (Subnet), bộ định tuyến (Router), cổng mạng (Port) và chuyển tiếp cổng (Port Forwarding) |
| - Use case *Quản lý bảo mật (Firewall & SSH Key)* cho phép Người dùng cấu hình tường lửa (Firewall), quy tắc tường lửa (Firewall Rule), gắn/gỡ tường lửa cho tài nguyên và quản lý khóa SSH (SSH Key) |
| - Use case *Quản lý ví & thanh toán* cho phép Người dùng xem số dư ví, tạo lệnh nạp tiền qua PayOS/VietQR, xác nhận giao dịch, theo dõi lịch sử giao dịch và cước phí sử dụng máy ảo theo giờ |
| - Use case *Gửi yêu cầu hỗ trợ & trò chuyện* cho phép Người dùng tạo phiếu yêu cầu hỗ trợ (Ticket), bình luận trao đổi và sử dụng phiên trò chuyện (Chat) trong hệ thống |
| - Use case *Quản lý tài khoản người dùng* cho phép Quản trị viên xem danh sách, tìm kiếm, lọc tài khoản theo vai trò/trạng thái và theo dõi các phiên đăng nhập (Sessions) |
| - Use case *Quản lý máy chủ vật lý (Server)* cho phép Quản trị viên thêm, cập nhật, xóa và đồng bộ trạng thái tài nguyên các máy chủ vật lý trong cụm hạ tầng |
| - Use case *Quản lý cấu hình (Flavor) & ảnh OS* cho phép Quản trị viên thêm, sửa, xóa các gói cấu hình máy ảo (Flavor) và quản lý danh sách ảnh hệ điều hành (Cloud Image) |
| - Use case *Quản lý tính năng hệ thống* cho phép Quản trị viên thêm, sửa, xóa và bật/tắt các tính năng (System Feature) trên toàn hệ thống |
| - Use case *Quản lý & xử lý yêu cầu hỗ trợ* cho phép Quản trị viên theo dõi toàn bộ yêu cầu hỗ trợ (Ticket) từ người dùng, cập nhật trạng thái xử lý và phản hồi bình luận |
| - Use case *Xem báo cáo thống kê & nhật ký hoạt động* cho phép Quản trị viên xem các báo cáo phân bổ tài nguyên, thống kê ticket, xu hướng sử dụng, biểu đồ nhiệt (Activity Heatmap) và tra cứu nhật ký hoạt động (Activity Log) |
