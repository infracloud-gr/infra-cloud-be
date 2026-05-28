package site.viosmash.infra.dto.request;

import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
public class RouterCreateRequest {

    private String name;

    private Integer type;

    private String networkId;
}