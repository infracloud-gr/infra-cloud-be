package site.viosmash.infra.agent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import site.viosmash.infra.entity.Network;
import site.viosmash.infra.entity.Server;
import site.viosmash.infra.schedule.NetworkScheduleJob;
import site.viosmash.infra.service.SshService;
import site.viosmash.infra.util.enums.Constant;
import site.viosmash.infra.util.enums.ServerType;
import site.viosmash.infra.util.enums.Status;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class NetworkAgentService {

    private final SshService sshService;

    public void createNetwork(Node node, Network network) {
        String scriptPath = Constant.OVS_LIBVIRT_SCRIPT;
        InputStream scriptStream = NetworkScheduleJob.class
                .getClassLoader()
                .getResourceAsStream(scriptPath);

        if (scriptStream == null) {
            throw new IllegalStateException("Cannot find script: " + scriptPath);
        }

        String params = String.format("%s %s", network.getOvsName(), network.getLibvirtNetworkName());

        try {
            sshService.executeScript(node, scriptStream, params, "auto-check-ovs-network.sh");
        } catch (IOException e) {
            log.error("[error][NetworkAgentServer][createNetwork]: failed to setup network: {} {}", e.getMessage(), network);
        }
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