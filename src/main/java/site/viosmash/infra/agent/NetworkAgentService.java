package site.viosmash.infra.agent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import site.viosmash.infra.entity.Network;
import site.viosmash.infra.schedule.NetworkScheduleJob;
import site.viosmash.infra.service.SshService;
import site.viosmash.infra.util.enums.Constant;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class NetworkAgentService {

    private final SshService sshService;

    public boolean createNetwork(Node node, Network network) {
        String scriptPath = Constant.OVS_LIBVIRT_SCRIPT;
        InputStream scriptStream = NetworkScheduleJob.class.getClassLoader().getResourceAsStream(scriptPath);

        if (scriptStream == null) {
            throw new IllegalStateException("Cannot find script: " + scriptPath);
        }

        String params = String.format("%s %s", network.getOvsName(), network.getLibvirtNetworkName());

        try {
            String result = sshService.executeScript(node, scriptStream, params, "auto-check-ovs-network.sh");

            log.info("[NetworkAgentServer][createNetwork] network={} node={} result={}", network.getName(), node.getIp(), result);
            return true;
        } catch (IOException e) {
            log.error("[NetworkAgentServer][createNetwork] Failed to setup network {} on node {}", network.getName(), node.getIp(), e);
        } catch (Exception e) {
            log.error("[NetworkAgentServer][createNetwork] Unexpected error while setting up network {} on node {}", network.getName(), node.getIp(), e);
        }

        return false;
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
                        # Already configured
                        ip netns add %4$s 2>/dev/null || true
                        ovs-vsctl --may-exist add-br %7$s
                        
                        if ip netns exec %4$s ip link show %1$s >/dev/null 2>&1 \
                            && ovs-vsctl port-to-br %3$s >/dev/null 2>&1; then
                            exit 0
                        fi
                        
                        # Cleanup old resources
                        ovs-vsctl --if-exists del-port %7$s %3$s >/dev/null 2>&1
                        
                        # Delete namespace end (this also removes the peer if it exists)
                        ip netns exec %4$s ip link delete %1$s >/dev/null 2>&1 || true
                        
                        # Delete any remaining host end
                        ip link delete %3$s >/dev/null 2>&1 || true
                        
                        # Create veth pair
                        ip link add %1$s type veth peer name %3$s
                        
                        # Configure MAC before moving to namespace
                        ip link set dev %1$s address %2$s
                        
                        # Move namespace end
                        ip link set %1$s netns %4$s
                        
                        # Bring up namespace interface
                        ip netns exec %4$s ip link set %1$s up
                        ip netns exec %4$s ip addr add %5$s dev %1$s
                        
                        # Bring up host interface
                        ip link set %3$s up
                        
                        # Attach to OVS bridge with VLAN tag
                        ovs-vsctl --may-exist add-port %7$s %3$s tag=%6$d
                        """,
                iface1,     // %1$s
                mac1,       // %2$s
                iface2,     // %3$s
                routerName, // %4$s
                ipCidr,     // %5$s
                vlanId,     // %6$d
                ovsName     // %7$s
        );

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