package site.viosmash.infra.dto.request;

import lombok.Data;

@Data
public class ResizeVolumeRequest {

    private String volumeId;

    private int sizeGB;
}
