package site.viosmash.infra.dto.response;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class VolumeResponse {

    private String id;

    private String name;

    private String description;

    private Integer sizeGB;

    private Integer status;

    private String virtualMachineId;

    public VolumeResponse(String id, String name, String description, Integer sizeGB, Integer status, String virtualMachineId) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.sizeGB = sizeGB;
        this.status = status;
        this.virtualMachineId = virtualMachineId;
    }
}