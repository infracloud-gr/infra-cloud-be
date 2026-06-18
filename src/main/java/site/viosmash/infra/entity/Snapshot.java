package site.viosmash.infra.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import lombok.Data;
import site.viosmash.infra.util.enums.Constant;

@Entity
@Table(name = "snapshot")
@Data
public class Snapshot extends BaseEntity {

    private String name;

    private String description;

    @Column(name = "vm_id")
    private String vmId;

    private String storageServerId;

    private int size;
}