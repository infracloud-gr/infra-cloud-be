package site.viosmash.infra.dto.request;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class PortCreateRequest {

    private String subnetId;

    private String deviceId;

    private Integer deviceType;

    private Integer status;
}