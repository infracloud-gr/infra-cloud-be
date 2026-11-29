package site.viosmash.infra.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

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

    @Size(max = 150, message = "Phòng ban tối đa 150 ký tự")
    private String department;

    @Size(max = 150, message = "Chức vụ tối đa 150 ký tự")
    private String position;

    private LocalDate dateOfBirth;

    @Size(max = 20, message = "Giới tính tối đa 20 ký tự")
    private String gender;
}
