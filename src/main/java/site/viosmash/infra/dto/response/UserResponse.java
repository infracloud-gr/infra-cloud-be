package site.viosmash.infra.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import site.viosmash.infra.entity.User;

import java.time.LocalDate;
import java.time.LocalDateTime;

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

    private LocalDate dateOfBirth;

    private String gender;

    private LocalDateTime createdAt;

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

    public static UserResponse fromEntity(User entity) {
        if (entity == null) {
            return null;
        }
        return new UserResponse(
                entity.getId(),
                entity.getEmail(),
                entity.getFullName(),
                entity.getPhone(),
                entity.getAvatar(),
                entity.getRoleType(),
                entity.getStatus(),
                entity.getAddress(),
                entity.getBio(),
                entity.getDepartment(),
                entity.getPosition(),
                entity.getDateOfBirth(),
                entity.getGender(),
                entity.getCreatedAt()
        );
    }
}