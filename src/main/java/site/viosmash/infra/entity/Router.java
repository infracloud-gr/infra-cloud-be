package site.viosmash.infra.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import lombok.Data;
import lombok.experimental.Accessors;
import site.viosmash.infra.util.enums.Constant;

@Entity
@Table(name = "router")
@Data
@Accessors(chain = true)
public class Router extends BaseEntity {

    private String name;

    private Integer type;

    @Column(name = "network_id")
    private String networkId;

    /**
     * get name router in server
     * @return
     */
    @Transient
    public String getInstanceName() {
        return String.format(Constant.ROUTER_PREFIX, this.getId());
    }
}