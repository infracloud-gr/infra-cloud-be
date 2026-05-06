package site.viosmash.infra.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Entity
@Accessors(chain = true)
@Table(name = "ssh_key")
public class SSHKey extends BaseEntity {

    private String name;

    @Column(columnDefinition = "TEXT", name = "private_key")
    private String privateKey;

    @Column(columnDefinition = "TEXT", name = "public_key")
    private String publicKey;
}