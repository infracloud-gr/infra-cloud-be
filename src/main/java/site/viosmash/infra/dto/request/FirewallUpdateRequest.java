package site.viosmash.infra.dto.request;

import lombok.Data;

@Data
public class FirewallUpdateRequest {

    private String name;

    private String description;
}