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

    @Column(name = "flavor_id")
    private String flavorId;

    private Integer ram;

    @Column(name = "vcpu")
    private Integer vcpu;

    @Column(name = "root_disk")
    private Integer rootDisk;

    @Column(name = "subnet_id")
    private String subnetId; // mac dinh luu them cho mang da dung khi tao may ao, dung cho viec port forwarding va lien quan den mang, do phai query lai

    private String ip; // mac dinh luu ip cua subnet khi tao may ao, dung cho viec tinh toan network

    @Column(name = "firewall_id")
    private String firewallId;

    @Column(name = "server_id")
    private String serverId;

    @Column(name = "volume_id")
    private String volumeId; // mac dinh luu them volume dau tien duoc tao cho rootDisk, khong can phai query trong tuong lai

    @Column(name = "cloud_image_id")
    private String cloudImageId;

    private String password;

    private String code;

    @Column(name = "ssh_id")
    private String sshId;

    @Column(name = "port_id")
    private String portId;

    @Column(name = "snapshot_id")
    private String snapshotId;

    @Column(name = "prev_server_id")
    private String prevServerId;

    @Column(name = "billing_type")
    private Integer billingType;

    public String getImage() {
        return Constant.CEPH_VM_POOL + "/" + getId();
    }
}