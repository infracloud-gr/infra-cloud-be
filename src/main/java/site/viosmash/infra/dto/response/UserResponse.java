package site.viosmash.infra.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserResponse {

    private String id;
    private String email;
    private String fullName;
    private String phone;
    private String avatar;
    private Integer roleType;
    private int status;
    private String address;
    private String bio;
    private String department;
    private String position;

    public UserResponse(String id, String email, String fullName, String phone, String avatar, Integer roleType, int status) {
        this.id = id;
        this.email = email;
        this.fullName = fullName;
        this.phone = phone;
        this.avatar = avatar;
        this.roleType = roleType;
        this.status = status;
    }

    public UserResponse(String id, String email, String fullName, String avatar, Integer roleType, int status) {
        this(id, email, fullName, null, avatar, roleType, status);
    }
}