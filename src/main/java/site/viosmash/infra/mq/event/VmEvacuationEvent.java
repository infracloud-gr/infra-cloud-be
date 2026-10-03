package site.viosmash.infra.mq.event;

import lombok.Data;
import lombok.experimental.Accessors;
import java.util.List;

@Data
@Accessors(chain = true)
public class VmEvacuationEvent {
    private String id;
    private String name;
    private String password;
    private String curServerId;
    private String desServerId;
    private Integer vCpu;
    private Integer ram;
    private Integer rootDisk;
    private String ip;
    private String mac;
    private String gateway;
    private List<String> domainNameServers;
    private String libvirtNetwork;
    private String template;
    private String cloudImagePath;
    private int os;
    private String osVariant;
    private String sshPublicKey;
    private String cidr;
}
