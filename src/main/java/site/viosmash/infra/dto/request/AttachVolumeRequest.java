package site.viosmash.infra.dto.request;

import lombok.Data;

@Data
public class AttachVolumeRequest {

    private String volumeId;

    private String vmId;
}
