package site.viosmash.infra.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class FlavorCreateRequest {

    @NotEmpty(message = "name of flavor can't be empty")
    private String name;

    @Min(value = 1, message = "ram must greater equal 1G")
    private Integer ram;

    @Min(value = 1, message = "vcpu must greater equal 1")
    private Integer vcpu;

    @Min(value = 1, message = "ram must greater equal 10G")
    private Integer rootDisk;

    private Integer billingType;

    private BigDecimal price;
}