package site.viosmash.infra.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Entity
@Table(name = "port")
@Accessors(chain = true)
public class Port extends BaseEntity {

    @Column(unique = true)
    private String iface;

    @Column(name = "subnet_id")
    private String subnetId;

    @Column(name = "device_id")
    private String deviceId;

    @Column(name = "device_type")
    private Integer deviceType;

    @Column(unique = true, name = "mac_address")
    private String macAddress;

    private String ip;

    @Column(name = "port_type")
    private Integer portType;
}