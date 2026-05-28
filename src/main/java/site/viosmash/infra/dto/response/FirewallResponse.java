package site.viosmash.infra.dto.response;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
public class FirewallResponse {

    private String id;

    private String name;

    private LocalDateTime createdAt;

    private String description;

    public FirewallResponse(String id, String name, LocalDateTime createdAt, String description) {
        this.id = id;
        this.name = name;
        this.createdAt = createdAt;
        this.description = description;
    }
}