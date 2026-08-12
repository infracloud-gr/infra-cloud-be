package site.viosmash.infra.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Data;

@Entity
@Table(name = "snapshot")
@Data
public class Snapshot extends BaseEntity {

    private String name;

    private String description;

    @Column(name = "vm_id")
    private String vmId;

    private int size;

    @Column(name = "parent_id")
    private String parentId;
}