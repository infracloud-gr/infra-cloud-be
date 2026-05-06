package site.viosmash.infra.dto.request;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

@Data
public class VolumeResizeRequest {

    @NotEmpty
    private String volumeId;

    private int sizeGB;
}