package site.viosmash.infra.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

@Data
@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "system_feature")
@Accessors(chain = true)
public class SystemFeature extends BaseEntity {

    @Column(name = "feature_code", nullable = false, unique = true)
    private Integer featureCode;

    @Column(name = "is_enabled", nullable = false)
    private Boolean isEnabled = false;

    @Column(name = "description")
    private String description;
}
