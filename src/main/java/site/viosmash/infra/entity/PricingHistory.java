package site.viosmash.infra.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "pricing_history")
@Accessors(chain = true)
public class PricingHistory extends BaseEntity {

    @Column(name = "vcpu_price_hour", nullable = false, precision = 19, scale = 4)
    private BigDecimal vcpuPriceHour = new BigDecimal("150.0000"); // 150 VND/vCPU/h

    @Column(name = "ram_gb_price_hour", nullable = false, precision = 19, scale = 4)
    private BigDecimal ramGbPriceHour = new BigDecimal("100.0000"); // 100 VND/GB RAM/h

    @Column(name = "storage_gb_price_hour", nullable = false, precision = 19, scale = 4)
    private BigDecimal storageGbPriceHour = new BigDecimal("2.0000"); // 2 VND/GB Disk/h

    @Column(name = "effective_from", nullable = false)
    private LocalDateTime effectiveFrom;

    @Column(name = "effective_to")
    private LocalDateTime effectiveTo;

    private Double rate;
}
