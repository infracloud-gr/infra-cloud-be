package site.viosmash.infra.dto.request;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

@Data
public class FirewallCreateRequest {

    @NotEmpty(message = "name of firewall can be empty")
    private String name;

    @NotEmpty(message = "description can't be empty")
    private String description;
}