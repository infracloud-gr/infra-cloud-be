package site.viosmash.infra.dto.response;

import lombok.Data;
import lombok.NoArgsConstructor;
import site.viosmash.infra.entity.Port;

import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
public class RouterResponse {

    private String id;

    private String name;

    private Integer type;

    private LocalDateTime createdAt;

    private String networkId;

    private String networkName;

    private List<Port> ports;

    public RouterResponse(String id, String name, Integer type, String networkId, String networkName, LocalDateTime createdAt) {
        this.id = id;
        this.name = name;
        this.type = type;
        this.networkId = networkId;
        this.networkName = networkName;
        this.createdAt = createdAt;
    }
}