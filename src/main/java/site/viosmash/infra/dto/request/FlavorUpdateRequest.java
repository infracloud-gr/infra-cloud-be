package site.viosmash.infra.dto.request;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class FlavorUpdateRequest {

    private String name;

    private Integer ram;

    private Integer vcpu;

    private Integer rootDisk;

    private Integer billingType;

    private BigDecimal price;
}