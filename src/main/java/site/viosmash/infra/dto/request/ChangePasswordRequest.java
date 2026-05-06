package site.viosmash.infra.dto.request;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

@Data
public class ChangePasswordRequest {

    @NotEmpty(message = "oldPassword is required")
    private String oldPassword;

    @NotEmpty(message = "newPassword is required")
    private String newPassword;
}