package site.viosmash.infra.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import lombok.Data;

@Data
@Entity
@Table(name = "network")
public class Network extends BaseEntity {

    private String name;

    private String code;

    @Column(name = "vxlan_id")
    private Integer vxlanId;


    @Transient
    public String getOvsName() {
        return "ovs-" + code;
    }

    @Transient
    public String getLibvirtNetworkName() {
        return "libvirt-" + code;
    }
}