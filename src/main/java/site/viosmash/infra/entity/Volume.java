package site.viosmash.infra.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import lombok.Data;
import lombok.experimental.Accessors;
import site.viosmash.infra.util.enums.Constant;

@Entity
@Table(name = "volume")
@Data
@Accessors(chain = true)
public class Volume extends BaseEntity {

    private String name;

    private String description;

    @Column(name = "size_gb")
    private Integer sizeGB;

    private Integer status;

    @Column(name = "storage_server_id")
    private String storageServerId;

    @Column(name = "virtual_machine_id")
    private String virtualMachineId;

    @Transient
    public String getFullPath() {
        return String.format("%s/%s",
                Constant.SERVER_STORAGE_PATH_ROOT + Constant.SERVER_STORAGE_PATH_VOLUME,
                getId() + ".qcow2");
    }

    @Transient
    public String getFullMountPath() {
        return String.format("%s/%s",
                String.format(Constant.SERVER_STORAGE_PATH_ROOT_MOUNT + Constant.SERVER_STORAGE_PATH_VOLUME, storageServerId),
                getId() + ".qcow2");
    }

    public void resize(int sizeGB) {
        this.sizeGB += sizeGB;
    }
}