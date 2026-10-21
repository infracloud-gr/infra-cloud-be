package site.viosmash.infra.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import lombok.Data;

@Table(name = "server")
@Entity
@Data
public class Server extends BaseEntity {

    @Column(unique = true)
    private String ip;

    @Column(name = "private_ip")
    private String privateIp;

    private String name;

    private String username;

    private String password;

    @Column(name = "ssh_key_id")
    private String sshKeyId;

    @Column(name = "ssh_private_key")
    private String sshPrivateKey;

    @Column(name = "ssh_public_key")
    private String sshPublicKey;

    private Float ram;

    private Integer cpu;

    @Column(name = "holding_cpu", columnDefinition = "integer default 0")
    private Integer holdingCpu = 0;

    @Column(name = "holding_ram", columnDefinition = "float default 0")
    private Float holdingRam = 0f;

    @Column(name = "holding_disk", columnDefinition = "integer default 0")
    private Float holdingDisk = 0f;

    @Column(name = "root_disk")
    private Float rootDisk;

    @Column(name = "used_ram", columnDefinition = "double default 0")
    private Float usedRam;

    @Column(name = "used_cpu", columnDefinition = "integer default 0")
    private Integer usedCpu;

    @Column(name = "used_disk", columnDefinition = "double default 0")
    private Float usedDisk;

    @Column(name = "ssh_port")
    private Integer sshPort;

    @Column(name = "mac_address")
    private String macAddress;

    @Column(name = "public_domain")
    private String publicDomain;

    @Column(name = "private_domain")
    private String privateDomain;

    private Integer type;

    @Column(name = "cpu_usage_percent")
    private Double cpuUsagePercent;

    @Column(name = "ram_usage_percent")
    private Double ramUsagePercent;

    @Column(name = "disk_usage_percent")
    private Double diskUsagePercent;

    @Transient
    public float getCpuRemaining() {
        return cpu - usedCpu - holdingCpu;
    }

    @Transient
    public float getRamRemaining() {
        return ram - usedRam -holdingRam;
    }

    @Transient
    public float getDiskRemaining() {
        return rootDisk - usedDisk;
    }

    public Double getDiskUsagePercent() {
        return diskUsagePercent == null ? 0 : diskUsagePercent;
    }

    public Double getRamUsagePercent() {
        return ramUsagePercent == null ? 0 : ramUsagePercent;
    }

    public Double getCpuUsagePercent() {
        return cpuUsagePercent == null ? 0 : cpuUsagePercent;
    }
}
