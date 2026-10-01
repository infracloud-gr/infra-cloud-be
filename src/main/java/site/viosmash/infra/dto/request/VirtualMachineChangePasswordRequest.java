package site.viosmash.infra.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class VirtualMachineChangePasswordRequest {
    
    @NotBlank(message = "ID máy ảo không được để trống")
    private String id;

    @NotBlank(message = "Mật khẩu mới không được để trống")
    private String newPassword;
}
