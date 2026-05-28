package site.viosmash.infra.dto.response;

import jakarta.persistence.Transient;
import lombok.Data;
import lombok.NoArgsConstructor;
import site.viosmash.infra.util.enums.Constant;

@Data
@NoArgsConstructor
public class VolumeResponse {

    private String id;

    private Integer sizeGB;

    private Integer status;

    private String storageServerId;

    private String virtualMachineId;

    private ServerResponse storageServer;

    public VolumeResponse(String id, Integer sizeGB, Integer status, String storageServerId, String virtualMachineId) {
        this.id = id;
        this.sizeGB = sizeGB;
        this.status = status;
        this.storageServerId = storageServerId;
        this.virtualMachineId = virtualMachineId;
    }

    public String getFullPath() {
        return String.format("%s/%s",
                Constant.SERVER_STORAGE_PATH_ROOT + Constant.SERVER_STORAGE_PATH_VOLUME,
                getId() + ".qcow2");
    }

    public String getFullMountPath() {
        return String.format("%s/%s",
                String.format(Constant.SERVER_STORAGE_PATH_ROOT_MOUNT + Constant.SERVER_STORAGE_PATH_VOLUME, storageServerId),
                getId() + ".qcow2");
    }
}