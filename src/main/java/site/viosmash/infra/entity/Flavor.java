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

    @Column(name = "billing_type")
    int billingType;

    private BigDecimal price = BigDecimal.ZERO;
}