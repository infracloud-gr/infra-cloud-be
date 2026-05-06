package site.viosmash.infra.dto.request;

import lombok.Data;

@Data
public class PortCreateRequest {

    private String subnetId;

    private String deviceId;

    private Integer deviceType;
}