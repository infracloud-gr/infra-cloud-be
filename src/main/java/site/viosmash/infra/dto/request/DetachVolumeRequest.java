package site.viosmash.infra.dto.request;

import lombok.Data;

@Data
public class DetachVolumeRequest {

    private String id;

    private String vmId;
}