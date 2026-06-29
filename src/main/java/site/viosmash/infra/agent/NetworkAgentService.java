package site.viosmash.infra.agent;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import site.viosmash.infra.service.SshService;
import site.viosmash.infra.util.enums.Constant;

import java.util.List;

@Service
@RequiredArgsConstructor
public class NetworkAgentService {

    private final SshService sshService;

    public String createRouter(Node node, String name) {
        String command = String.format("ip netns add %s", name);
        String messageResult = sshService.executeCommand(node, command);
        return messageResult;
    }

    public String removeRouter(Node node, List<String> ovsPeerInterfaces, String name) {
        StringBuilder builder = new StringBuilder();
        for (String ovsPeerInterface : ovsPeerInterfaces) {
            builder.append(String.format("ovs-vsctl del-port %s %s", Constant.DEFAULT_OVS_BRIDGE, ovsPeerInterface));
        }

        String command = "ip netns rm " + name;
        return sshService.executeCommand(node, command);
    }


    public String attachPortRouter(Node node, String iface1, String mac1, String iface2, String routerName, String ipCidr, int vlanId, String ovsName) {
        String commands = String.format("""
                            ovs-vsctl del-port %s > /dev/null 2>&1
                            ip link delete %s > /dev/null 2>&1
                            ip link add %s type veth peer name %s > /dev/null 2>&1
                        
                            ip link set dev %s address %s > /dev/null 2>&1
                        
                            ip link set %s netns %s > /dev/null 2>&1
                            ip netns exec %s ip link set %s up > /dev/null 2>&1
                        
                            ip link set %s up > /dev/null 2>&1
                            ovs-vsctl add-port %s %s tag=%d > /dev/null 2>&1
                            ip netns exec %s ip addr add %s dev %s > /dev/null 2>&1
                        """,
                iface2, iface1, iface1, iface2,
                iface1, mac1, iface1, routerName,
                routerName, iface1, iface2,
                ovsName, iface2, vlanId,
                routerName, ipCidr, iface1);

        return sshService.executeCommand(node, commands);
    }

    public String removePortRouter(Node node, String routerName, String routerIface, String peerNameIface) {
        String commands = String.format("""
                            ip netns exec %s ip link set %s down
                            ip netns exec %s ip link delete %s
                            ovs-vsctl del-port %s
                        """,
                routerName, routerIface,
                routerName, routerIface, peerNameIface);
        return sshService.executeCommand(node, commands);
    }

}