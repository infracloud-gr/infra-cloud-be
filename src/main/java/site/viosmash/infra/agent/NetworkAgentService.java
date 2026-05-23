package site.viosmash.infra.agent;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import site.viosmash.infra.service.SshService;

import java.util.List;

@Service
@RequiredArgsConstructor
public class NetworkAgentService {

    private final SshService sshService;

    public String createRouter(
            Node node,
            String name
    ) {
        String command = String.format("ip netns add %s", name);
        String messageResult = sshService.executeCommand(node, command);
        return messageResult;
    }



    public String removeRouter(
            Node node,
            List<String> ovsPeerInterfaces,
            String name
    ) {
        StringBuilder builder = new StringBuilder();
        for(String ovsPeerInterface : ovsPeerInterfaces) {
            builder.append(String.format("ovs-vsctl del-port %s %s", OvsService.DEFAULT_BRIDGE, ovsPeerInterface));
        }
        /**
         * delete port in ovs
         */

        String command = "ip netns rm " + name;
        return sshService.executeCommand(node, command);
    }


    public String attachPortRouter(Node node,
                                   String iface1,
                                   String mac1,
                                   String iface2,
                                   String routerName,
                                   String ipCidr,
                                   int vlanId,
                                   String ovsName) {
        String commands = String.format("""
                    
                    ovs-vsctl del-port %s
                    ip link add %s type veth peer name %s
                   
                    ip link set dev %s address %s
                   
                    ip link set %s netns %s
                    ip netns exec %s ip link set %s up
                    
                    ip link set %s up
                    ovs-vsctl add-port %s %s tag=%d
                    ip netns exec %s ip addr add %s dev %s
                """,
                iface2, iface1, iface2,
                iface1, mac1,
                iface1, routerName,
                routerName, iface1,
                iface2,
                ovsName, iface2, vlanId,
                routerName, ipCidr, iface1);

        return sshService.executeCommand(node, commands);
    }

    public String removePortRouter(Node node,
                                   String routerName,
                                   String routerIface,
                                   String peerNameIface) {
        String commands = String.format("""
                    ip netns exec %s ip link set %s down
                    ip netns exec %s ip link delete %s
                    ovs-vsctl del-port %s %s
                """,
                routerName, routerIface,
                routerName, routerIface,
                OvsService.DEFAULT_BRIDGE, peerNameIface);
        return sshService.executeCommand(node, commands);
    }

}