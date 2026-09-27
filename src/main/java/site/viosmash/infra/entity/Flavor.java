package site.viosmash.infra.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;

@Data
@Entity
@Table(name = "flavor")
@Accessors(chain = true)
public class Flavor extends BaseEntity {

    private String name;

    private Integer vcpu;

    private Integer ram;

    @Column(name = "root_disk")
    private Integer rootDisk;

    /**
     * Giá VND mỗi giờ cho flavor này (flat-rate per-VM billing).
     * Được snapshot vào VmUsageSession khi VM được bật/tạo.
     */
    @Column(name = "price_per_hour", nullable = false, precision = 19, scale = 4)
    private BigDecimal pricePerHour = BigDecimal.ZERO;
}