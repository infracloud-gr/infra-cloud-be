package site.viosmash.infra.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Table(name = "user")
@Entity
@Accessors(chain = true)
public class User extends BaseEntity {

    @Column(unique = true)
    private String email;

    @Column(nullable = false)
    @JsonIgnore
    private String password;

    @Column(name = "full_name")
    private String fullName;

    @Column(name = "phone", length = 20)
    private String phone;

    private String avatar;

    @Column(name = "role_type")
    private Integer roleType;

    private int status;

    @Column(name = "address", length = 255)
    private String address;
}