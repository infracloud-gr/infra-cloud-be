package site.viosmash.infra.dto.request;

import lombok.Data;

@Data
public class RouterCreateRequest {

    private String name;

    private Integer type;

    private String networkId;
}