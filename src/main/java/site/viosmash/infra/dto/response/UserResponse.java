package site.viosmash.infra.dto.response;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class UserResponse {

    private String id;

    private String email;

    private String fullName;

    private String avatar;

    private Integer roleType;

    private int status;

    public UserResponse(String id, String email, String fullName, String avatar, Integer roleType, int status) {
        this.id = id;
        this.email = email;
        this.fullName = fullName;
        this.avatar = avatar;
        this.roleType = roleType;
        this.status = status;
    }
}