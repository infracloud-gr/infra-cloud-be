package site.viosmash.infra.dto.request;

import lombok.Data;

@Data
public class NetworkUpdateRequest {

    private String name;

    private Integer isEnableNat;
}