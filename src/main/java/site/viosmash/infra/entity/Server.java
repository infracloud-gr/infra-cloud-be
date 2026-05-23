package site.viosmash.infra.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import lombok.Data;
import site.viosmash.infra.util.enums.Constant;

@Table(name = "server")
@Entity
@Data
public class Server extends BaseEntity {

    /**
     * Note:
     * username: default is root(if admin don't provide)
     * password and sshPrivateKey can null but one of them must have value
     * ram: unit is MB
     * disk: unit is GB
     */

    @Column(unique = true)
    private String ip;

    private String name;

    private String username;

    private String password;

    @Column(name = "ssh_key_id")
    private String sshKeyId;

    @Column(name = "ssh_private_key")
    private String sshPrivateKey;

    @Column(name = "ssh_public_key")
    private String sshPublicKey;

    @Column(name = "is_key_copied", columnDefinition = "integer default 0")
    private Integer isKeyCopied;

    private Float ram;

    private Integer cpu;

    @Column(name = "root_disk")
    private Float rootDisk;

    @Column(name = "used_ram", columnDefinition = "double default 0")
    private Float usedRam;

    @Column(name = "used_cpu", columnDefinition = "integer default 0")
    private Integer usedCpu;

    @Column(name = "used_disk", columnDefinition = "double default 0")
    private Float usedDisk;

    @Column(name = "real_used_disk", columnDefinition = "double default 0")
    private Float realUsedDisk;

    @Column(name = "ssh_port")
    private Integer sshPort;

    @Column(name = "mac_address")
    private String macAddress;

    private String domain;

    private Integer type;

    @Column(name = "is_created_pool")
    private Boolean isCreatedPool;



    @Transient
    public String getExportPath() {
        return String.format("%s/%s", Constant.SERVER_STORAGE_PATH_VOLUME, getId());
    }
}
