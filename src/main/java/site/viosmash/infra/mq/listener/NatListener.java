package site.viosmash.infra.mq.listener;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import site.viosmash.infra.agent.Node;
import site.viosmash.infra.entity.Port;
import site.viosmash.infra.entity.Router;
import site.viosmash.infra.entity.Server;
import site.viosmash.infra.entity.Subnet;
import site.viosmash.infra.mq.event.NatEvent;
import site.viosmash.infra.repository.PortRepository;
import site.viosmash.infra.repository.RouterRepository;
import site.viosmash.infra.repository.ServerRepository;
import site.viosmash.infra.repository.SubnetRepository;
import site.viosmash.infra.service.SshService;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.*;

import java.net.UnknownHostException;
import java.util.List;
import java.util.UUID;

@RequiredArgsConstructor
@Component
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class NatListener {

    ServerRepository serverRepository;

    RouterRepository routerRepository;

    SubnetRepository subnetRepository;

    PortRepository portRepository;

    SshService sshService;

    Util util;

    @Async("taskExecutor")
    @EventListener
    @Transactional
    public void listen(NatEvent event) throws UnknownHostException {

        Server server = serverRepository.findAllByKeyword(ServerType.ROUTER.getValue(), null, Status.ACTIVE.getValue())
                .stream().findAny()
                .orElseThrow(() -> new IllegalArgumentException("not found external router"));
        if (server == null) return;

        List<Server> computeServers = this.serverRepository.findAllByKeyword(ServerType.COMPUTE.getValue(), null, Status.ACTIVE.getValue());
        if (CollectionUtils.isEmpty(computeServers)) return;

        Router router = this.routerRepository.findByNetworkId(event.getNetworkId()).orElse(null);
        if (router == null) return;

        Subnet natSubnet = this.subnetRepository.findById(Constant.NAT_SUBNET_ID).get();
        Port port = this.portRepository.findOneByKeyword(null, null, null, null, DeviceType.ROUTER.getValue(), router.getId(), PortType.NAT.getValue(), null, null).orElse(null);
        if (port == null) {
            port = new Port()
                    .setDeviceType(DeviceType.ROUTER.getValue())
                    .setPortType(PortType.NAT.getValue())
                    .setSubnetId(Constant.NAT_SUBNET_ID)
                    .setDeviceId(router.getId());

            String macAddress = util.randomMacAddress().toLowerCase();
            while (portRepository.findOneByKeyword(null, macAddress, null, null, null, null, null, null, null).isPresent()) {
                macAddress = util.randomMacAddress();
            }

            String iface = "_" + UUID.randomUUID().toString().substring(0, 10);
            while (this.portRepository.findOneByKeyword(iface, null, null, null, null, null, null, null, null).isPresent()) {
                iface = "_" + UUID.randomUUID().toString().substring(0, 10);
            }

            port.setMacAddress(macAddress).setIface(iface).setStatus(Status.ACTIVE.getValue());

            List<String> ips = util.getUsableIpsInRange(natSubnet.getCidr(), natSubnet.getStartIp(), natSubnet.getEndIp());
            for (String ip : ips) {
                boolean isEmpty = this.portRepository.findOneByKeyword(null, null, ip, Constant.NAT_SUBNET_ID, DeviceType.ROUTER.getValue(), null, PortType.NAT.getValue(), null, null).isEmpty();
                if (isEmpty) {
                    port.setIp(ip);
                    break;
                }
            }

            portRepository.save(port);
        }

        if (event.getIsEnableNat() == 1) {
            for (Server compute : computeServers) {
                apply(compute, router, port, natSubnet);
            }

            checkOvs(server, natSubnet);
        } else {
            String command = String.format("""
                    ip netns exec %2$s bash -c '
                        iptables -t nat -C POSTROUTING -o %1$s -j MASQUERADE 2>/dev/null &&
                        iptables -t nat -D POSTROUTING -o %1$s -j MASQUERADE
                    '
                    """, port.getIface(), router.getInstanceName());

            for (Server compute : computeServers) {
                sshService.executeCommand(util.copy(compute, Node.class), command);
            }
        }
    }

    private void apply(Server server, Router router, Port natPort, Subnet subnet) {
        String ip = natPort.getIp() + "/" + subnet.getCidr().split("/")[1];

        String commands = String.format("""
                        ovs-vsctl br-exists %5$s >/dev/null 2>&1 || ovs-vsctl add-br %5$s
                        
                        # Create veth pair if it doesn't exist
                        ip link show %1$s >/dev/null 2>&1 || \
                            ip link add %1$s type veth peer name %2$s
                        
                        # Move one end into router namespace if not already there
                        if ! ip netns exec %3$s ip link show %1$s >/dev/null 2>&1; then
                            ip link set %1$s netns %3$s
                        fi
                        
                        # Configure router interface
                        ip netns exec %3$s ip link set lo up
                        ip netns exec %3$s ip link set %1$s up
                        
                        ip netns exec %3$s sh -c \
                            "ip addr show dev %1$s | grep -qw '%4$s' || ip addr add %4$s dev %1$s"
                        
                        # Configure OVS side
                        ip link set %2$s up
                        
                        ovs-vsctl list-ports %5$s | grep -qw %2$s || \
                            ovs-vsctl add-port %5$s %2$s
                        
                        # Default route
                        ip netns exec %3$s ip route show default | grep -q "via %6$s" || \
                            ip netns exec %3$s ip route add default via %6$s dev %1$s
                        
                        # Enable forwarding
                        ip netns exec %3$s sysctl -w net.ipv4.ip_forward=1 >/dev/null
                        
                        # NAT rule
                        ip netns exec %3$s iptables -t nat -C POSTROUTING \
                            -o %1$s -j MASQUERADE 2>/dev/null || \
                        ip netns exec %3$s iptables -t nat -A POSTROUTING \
                            -o %1$s -j MASQUERADE
                        """,
                natPort.getIface(),                  // %1$s router interface
                "ovs-" + natPort.getIface(),         // %2$s ovs interface
                router.getInstanceName(),            // %3$s namespace
                ip,                                 // %4$s IP/CIDR
                Constant.NAT_OVS_NETWORK,           // %5$s OVS bridge
                subnet.getGatewayIp()               // %6$s gateway
        );

        sshService.executeCommand(util.copy(server, Node.class), commands);
    }

    private void checkOvs(Server server, Subnet subnet) {
        String gateway = subnet.getGatewayIp() + "/" + subnet.getCidr().split("/")[1];

        String commands = String.format("""
                        # Create bridge if it doesn't exist
                        ovs-vsctl br-exists %1$s >/dev/null 2>&1 || ovs-vsctl add-br %1$s
                        
                        # Bring bridge up
                        ip link set %1$s up
                        
                        # Add gateway IP only if it doesn't already exist
                        ip addr show dev %1$s | grep -qw "%2$s" || ip addr add %2$s dev %1$s
                        
                        # Find interface containing the server IP
                        INTERFACE_NAME=$(ip -o addr show | awk '$4 ~ /^%3$s\\// {print $2; exit}')
                        
                        sysctl -w net.ipv4.ip_forward=1 >/dev/null
                        
                        iptables -C FORWARD -i %1$s -o "$INTERFACE_NAME" -s %4$s -j ACCEPT 2>/dev/null || \
                        iptables -A FORWARD -i %1$s -o "$INTERFACE_NAME" -s %4$s -j ACCEPT
                        
                        # Allow return traffic: Internet -> VM/NAT network
                        iptables -C FORWARD -i "$INTERFACE_NAME" -o %1$s -m conntrack --ctstate ESTABLISHED,RELATED -j ACCEPT 2>/dev/null || \
                        iptables -A FORWARD -i "$INTERFACE_NAME" -o %1$s -m conntrack --ctstate ESTABLISHED,RELATED -j ACCEPT
                        
                        # Add MASQUERADE rule only if it doesn't already exist
                        iptables -t nat -C POSTROUTING -s %4$s -o "$INTERFACE_NAME" -j MASQUERADE 2>/dev/null || \
                        iptables -t nat -A POSTROUTING -s %4$s -o "$INTERFACE_NAME" -j MASQUERADE
                        """,
                Constant.NAT_OVS_NETWORK,
                gateway,
                server.getIp(),
                subnet.getCidr()
        );

        sshService.executeCommand(util.copy(server, Node.class), commands);
    }
}   
