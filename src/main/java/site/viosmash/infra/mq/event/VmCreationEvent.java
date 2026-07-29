package site.viosmash.infra.mq.event;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;

@Data
@Accessors(chain = true)
public class VmCreationEvent {

    private String id;

    private String name;

    private Integer ram;

    private int vCpu;

    private Integer rootDisk;

    private String password;

    private String sshPublicKey;

    private String ip;

    private String mac;

    private String cidr;

    private int vlanId;

    private String libvirtNetwork;

    private String gateway;

    private List<String> domainNameServers;

    private String cloudImagePath;

    private String osVariant;

    private Integer os;

    private String template;

    private String serverId;
}
