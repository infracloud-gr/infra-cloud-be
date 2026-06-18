package site.viosmash.infra.dto.response;

import lombok.Data;
import lombok.NoArgsConstructor;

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
}