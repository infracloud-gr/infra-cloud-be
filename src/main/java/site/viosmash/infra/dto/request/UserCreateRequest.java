package site.viosmash.infra.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import site.viosmash.infra.util.enums.Constant;

@Data
public class UserCreateRequest {

    @Pattern(regexp = Constant.EMAIL_REGEX, message = "Your email invalid")
    private String email;

    @Size(min = 8, message = "Password must has at least 8 character")
    private String password;

    @NotEmpty(message = "fullName is required")
    private String fullName;
}