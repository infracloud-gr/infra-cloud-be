package site.viosmash.infra.dto.response;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class VolumeResponse {

    private String id;

    private Integer sizeGB;

    private Integer status;

    private String virtualMachineId;

    public VolumeResponse(String id, Integer sizeGB, Integer status, String virtualMachineId) {
        this.id = id;
        this.sizeGB = sizeGB;
        this.status = status;
        this.virtualMachineId = virtualMachineId;
    }
}