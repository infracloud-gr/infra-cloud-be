package site.viosmash.infra.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Data;

@Data
@Entity
@Table(name = "firewall")
public class Firewall extends BaseEntity {

    private String name;

    private String description;

    @Column(name = "is_default")
    private boolean isDefault;
}