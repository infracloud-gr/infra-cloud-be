package site.viosmash.infra.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.experimental.Accessors;
import site.viosmash.infra.util.enums.Constant;

@Data
@Entity
@Accessors(chain = true)
@Table(name = "virtual_machine")
public class VirtualMachine extends BaseEntity {

    private String name;

    private Integer ram;

    @Column(name = "vcpu")
    private Integer vcpu;

    @Column(name = "root_disk")
    private Integer rootDisk;

    @Column(name = "subnet_id")
    private String subnetId;

    private String ip;

    @Column(name = "firewall_id")
    private String firewallId;

    @Column(name = "ssh_private_key")
    private String sshPrivateKey;

    @Column(name = "ssh_public_key")
    private String sshPublicKey;

    @Column(name = "server_id")
    private String serverId;

    @Column(name = "volume_id")
    private String volumeId;

    @Column(name = "cloud_image_id")
    private String cloudImageId;

    private String password;

    private String code;

    public String getImage() {
        return Constant.CEPH_VM_POOL + "/" + getId();
    }
}