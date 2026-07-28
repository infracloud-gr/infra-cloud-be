package site.viosmash.infra.dto.request;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

@Data
public class NetworkCreateRequest {

    @NotEmpty(message = "name of network can't be empty")
    private String name;

    private Integer isEnableNat;
}