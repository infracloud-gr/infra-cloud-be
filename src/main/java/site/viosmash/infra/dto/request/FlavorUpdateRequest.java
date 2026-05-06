package site.viosmash.infra.dto.request;

import lombok.Data;

@Data
public class FlavorUpdateRequest {

    private String name;

    private Integer ram;

    private Integer vcpu;

    private Integer rootDisk;
}