package site.viosmash.infra.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateProfileRequest {

    @NotBlank(message = "Họ và tên không được để trống")
    @Size(max = 100, message = "Họ và tên không vượt quá 100 ký tự")
    private String fullName;

    @Pattern(regexp = "^$|^(0|\\+84)[3|5|7|8|9][0-9]{8}$", message = "Số điện thoại không hợp lệ")
    private String phone;

    private String avatar;

    @Size(max = 255, message = "Địa chỉ tối đa 255 ký tự")
    private String address;

    @Size(max = 500, message = "Giới thiệu bản thân tối đa 500 ký tự")
    private String bio;

    @Size(max = 100, message = "Phòng ban tối đa 100 ký tự")
    private String department;

    @Size(max = 100, message = "Chức danh tối đa 100 ký tự")
    private String position;
}
