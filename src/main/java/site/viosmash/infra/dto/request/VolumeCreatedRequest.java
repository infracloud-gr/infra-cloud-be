package site.viosmash.infra.dto.request;

import lombok.Data;
import site.viosmash.infra.util.enums.VolumeType;

@Data
public class VolumeCreatedRequest {

    private String name;

    private Integer sizeGB;

    private String vmId;

    private String description;

    private Integer type = VolumeType.DATA_DISK.getValue();
}