package site.viosmash.infra.dto.response;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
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

    private Integer billingType;

    /** Giá VND/giờ cho flavor này (flat-rate per-VM billing). */
    private BigDecimal price;

    public FlavorResponse(String id, LocalDateTime createdAt, String name, Integer vcpu, Integer ram, Integer rootDisk, Integer billingType) {
        this.id = id;
        this.createdAt = createdAt;
        this.name = name;
        this.vcpu = vcpu;
        this.ram = ram;
        this.rootDisk = rootDisk;
        this.billingType = billingType;
    }

    public FlavorResponse(String id, LocalDateTime createdAt, String name, Integer vcpu, Integer ram, Integer rootDisk, Integer billingType, BigDecimal pricePerHour) {
        this(id, createdAt, name, vcpu, ram, rootDisk, billingType);
        this.price = pricePerHour;
    }
}
