package site.viosmash.infra.dto.request;

import lombok.Data;
import lombok.experimental.Accessors;
import site.viosmash.infra.util.enums.VolumeType;

@Data
@Accessors(chain = true)
public class VolumeCreatedRequest {

    private String name;

    private Integer sizeGB;

    private String vmId;

    private String description;

    private int type;
}