package site.viosmash.infra.agent;

import org.springframework.stereotype.Service;
import site.viosmash.infra.service.SshService;

@Service
public class OvsService {

    public static final String DEFAULT_BRIDGE = "br-int";

    public OvsService(SshService sshService) {
        this.sshService = sshService;
    }


    public String createVxLan(Node node,
                              String vxLanIface) {
        return null;
    }

    

    private final SshService sshService;
    private final String VSWITCH_PREFIX = "vSwitch-";
//    private final String VETHERNET_PREFIX = "vEthernet-";

    public void createBridge(Node node, long networkId) {
        String command = String.format(
                "ovs-vsctl add-br %s", VSWITCH_PREFIX+ networkId
        );
        sshService.executeCommand(node, command);
    }
    public void deleteBridge(Node node, long networkId) {
        String command = String.format(
                "ovs-vsctl del-br %s", VSWITCH_PREFIX+ networkId
        );
        sshService.executeCommand(node, command);
    }

    public void addPort(Node node, String projectId, String portId) {
//        String veth = VETHERNET_PREFIX + portId;
//        String peerVeth = VSWITCH_PREFIX + portId;
//        String vSwitch = VSWITCH_PREFIX + projectId;
//
//        String command = String.format(
//                "ip link add %s type veth peer name %s",
//                veth,
//                peerVeth
//        );
//
//        sshService.executeCommand(node, command);
//
//
//        command = String.format(
//                "ovs-vsctl add-port %s %s",
//                vSwitch,
//                veth
//        );
//
//        sshService.executeCommand(node, command);


    }

    public void addPort(String projectId, String portId, String remoteIp) {

    }
}