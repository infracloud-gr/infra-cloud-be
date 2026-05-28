package site.viosmash.infra.dto.response;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
public class FlavorResponse {
    private String id;

    private LocalDateTime createdAt;

    private String name;

    private Integer vcpu;

    private Integer ram;

    private Integer rootDisk;

    public FlavorResponse(String id, LocalDateTime createdAt, String name, Integer vcpu, Integer ram, Integer rootDisk) {
        this.id = id;
        this.createdAt = createdAt;
        this.name = name;
        this.vcpu = vcpu;
        this.ram = ram;
        this.rootDisk = rootDisk;
    }
}