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

    @Column(name = "storage_server_id")
    private String storageServerId;

    @Column(name = "virtual_machine_id")
    private String virtualMachineId;

    private Integer type;

    @Transient
    public String getFullPath() {
        return Constant.STORAGE_SERVER_VM_STORAGE_PATH + "/" + getId() + ".qcow2";
    }

    public void resize(int sizeGB) {
        this.sizeGB += sizeGB;
    }
}