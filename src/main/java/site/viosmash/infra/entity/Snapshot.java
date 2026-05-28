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

    @Transient
    public String getFullPath() {
        return String.format("%s/%s",
                Constant.SERVER_STORAGE_PATH_ROOT + Constant.SERVER_STORAGE_PATH_SNAPSHOT,
                getId() + ".qcow2");
    }

    @Transient
    public String getFullMountPath() {
        return String.format("%s/%s",
                String.format(Constant.SERVER_STORAGE_PATH_ROOT_MOUNT + Constant.SERVER_STORAGE_PATH_SNAPSHOT, storageServerId),
                getId() + ".qcow2");
    }
}