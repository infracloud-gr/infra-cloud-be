package site.viosmash.infra.mq.listener;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;
import site.viosmash.infra.agent.NetworkAgentService;
import site.viosmash.infra.agent.Node;
import site.viosmash.infra.dto.request.VMInterfaceConfigRequest;
import site.viosmash.infra.dto.response.PortResponse;
import site.viosmash.infra.dto.response.VirtualMachineResponse;
import site.viosmash.infra.entity.Port;
import site.viosmash.infra.entity.Server;
import site.viosmash.infra.mq.event.AttachPortEvent;
import site.viosmash.infra.repository.PortRepository;
import site.viosmash.infra.repository.ServerRepository;
import site.viosmash.infra.repository.VirtualMachineRepository;
import site.viosmash.infra.service.SshService;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.DeviceType;
import site.viosmash.infra.util.enums.OperatingSystemType;
import site.viosmash.infra.util.enums.ServerType;
import site.viosmash.infra.util.enums.Status;

import java.nio.charset.StandardCharsets;
import java.util.*;

@Slf4j
@RequiredArgsConstructor
@Component
@FieldDefaults(makeFinal = true, level = AccessLevel.PRIVATE)
public class AttachPortListener {

    PortRepository portRepository;

    VirtualMachineRepository virtualMachineRepository;

    ServerRepository serverRepository;

    SshService sshService;

    NetworkAgentService networkAgentService;

    Util util;

    @Async("taskExecutor")
    @TransactionalEventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void listen(AttachPortEvent event) {
        Port port = this.portRepository.findById(event.getPortId()).orElseThrow(() -> new IllegalArgumentException("not found port with id: " + event.getPortId()));

        try {
            if (port.getDeviceType() == DeviceType.VM_INSTANCE.getValue()) {
                attachForVirtualMachine(port, event);
            } else if (port.getDeviceType() == DeviceType.ROUTER.getValue()) {
                attachForRouter(port, event);
            }
        } catch (Exception ex) {
            ex.printStackTrace();
            log.error("Cant attach port with id: {}", event.getPortId());
            port.setStatus(Status.FAILED.getValue());
        }

        portRepository.save(port);
    }

    private void attachForRouter(Port port, AttachPortEvent event) {
        List<Server> computeServers = serverRepository.findAllByKeyword(ServerType.COMPUTE.getValue(), null, Status.ACTIVE.getValue());
        for (Server server : computeServers) {
            networkAgentService.attachPortRouter(util.copy(server, Node.class), port.getIface(), port.getMacAddress(), "ovs-" + port.getIface(), event.getRouterName(), event.getIpCidr(), event.getVlanId(), event.getOvsNetworkName());
        }
        port.setStatus(Status.ACTIVE.getValue());
    }

    private void attachForVirtualMachine(Port port, AttachPortEvent event) {
        VirtualMachineResponse vm = virtualMachineRepository.findOneById(port.getDeviceId()).orElseThrow(() -> new IllegalArgumentException("not found vm with id" + port.getDeviceId()));

        List<VMInterfaceConfigRequest> ifaceConfigs = new ArrayList<>();
        List<PortResponse> ports = portRepository.findAllByKeyword(vm.getId(), DeviceType.VM_INSTANCE.getValue(), null);

        if (!ports.isEmpty()) {
            for (PortResponse p : ports) {
                if (p.getIp().equals(vm.getIp())) continue;
                ifaceConfigs.add(new VMInterfaceConfigRequest().setIp(p.getIp()).setOvs(p.getNetworkOvsName()).setMac(p.getMacAddress()).setVlanId(p.getVlanId()).setGateway(p.getGateway()).setName(p.getIface()).setDnses(p.getDomainNameServers()));
            }
        }

        if (vm.getComputeServer().getStatus() != Status.ACTIVE.getValue()) {
            throw new IllegalArgumentException("Server with ip: " + vm.getComputeServer().getIp() + " is shutdown");
        }

        StringBuilder builder = new StringBuilder();
        builder.append(String.format("""
                virsh attach-interface \\
                  --domain %s \\
                  --type network \\
                  --source %s \\
                  --model virtio \\
                  --mac %s \\
                  --config --live
                
                OVS_PORT=$(sudo virsh domiflist %s | awk '$5=="%s" {print $1}')
                ovs-vsctl set port "$OVS_PORT" tag=%d
                """, vm.getId(), event.getLibvirtNetworkName(), port.getMacAddress(), vm.getId(), port.getMacAddress(), event.getVlanId()));
        builder.append(String.format("\nip netns exec %s rm -f /root/.ssh/known_hosts", event.getRouterName()));

        Node node = util.copy(vm.getComputeServer(), Node.class);
        builder.append("\n" + reinitVMInstanceNetwork(ifaceConfigs, vm, event.getRouterName()));

        port.setStatus(Status.ACTIVE.getValue());
        sshService.executeCommand(node, builder.toString());
    }

    public String reinitVMInstanceNetwork(List<VMInterfaceConfigRequest> ifaceConfigs, VirtualMachineResponse vm, String networkRouter) {

        String innerScript;

        if (vm.getOs() == OperatingSystemType.CENTOS.getValue()) {
            innerScript = buildCentosNetworkScript(ifaceConfigs);
        } else if (vm.getOs() == OperatingSystemType.UBUNTU.getValue()) {
            innerScript = buildUbuntuNetworkScript(ifaceConfigs);
        } else {
            return "";
        }

        String base64Script = Base64.getEncoder().encodeToString(innerScript.getBytes(StandardCharsets.UTF_8));

        String finalCommand = String.format("ip netns exec %s sshpass -p '%s' ssh -o StrictHostKeyChecking=no root@%s " + "\"echo '%s' | base64 -d | bash\"", networkRouter, vm.getPassword(), vm.getIp(), base64Script);

        return finalCommand;
    }

    private String buildUbuntuNetworkScript(List<VMInterfaceConfigRequest> ifaceConfigs) {
        String netPlan = generateUbuntuIfcfgContent(ifaceConfigs);

        return String.format("""
                #!/bin/bash
                set -euo pipefail
                
                echo "[INFO] Writing Netplan config..."
                cat <<'EOF' > /etc/netplan/01-netcfg.yaml
                %s
                EOF
                
                chmod 600 /etc/netplan/01-netcfg.yaml
                
                echo "[INFO] Disabling cloud-init networking..."
                mkdir -p /etc/cloud/cloud.cfg.d
                cat <<'EOF' > /etc/cloud/cloud.cfg.d/99-disable-network-config.cfg
                network: {config: disabled}
                EOF
                
                rm -f /etc/netplan/50-cloud-init.yaml
                
                echo "[INFO] Generating Netplan..."
                netplan generate
                
                echo "[INFO] Applying Netplan..."
                netplan apply
                
                echo "[INFO] Netplan applied successfully"
                ip addr show
                """, netPlan);
    }

    private String buildCentosNetworkScript(List<VMInterfaceConfigRequest> ifaceConfigs) {
        StringBuilder scriptBuilder = new StringBuilder();
        scriptBuilder.append("""
                #!/bin/bash
                set -euo pipefail
                
                echo "[INFO] Writing CentOS network scripts..."
                """);

        for (VMInterfaceConfigRequest config : ifaceConfigs) {
            String targetMac = config.getMac() != null ? config.getMac() : "";
            String fallbackName = config.getName();

            // 1. Bash logic to find the real OS interface (e.g., eth1) by matching the MAC address
            scriptBuilder.append(String.format("""
                    
                    TARGET_MAC="%s"
                    if [ -n "$TARGET_MAC" ]; then
                        # Find interface name by MAC address, handling potential veth '@' symbols
                        REAL_IFACE=$(ip -o link | grep -i "$TARGET_MAC" | awk -F': ' '{print $2}' | cut -d'@' -f1 | tr -d ' ' || true)
                    else
                        REAL_IFACE=""
                    fi
                    
                    # Fallback to the provided DTO name if MAC is missing or not found
                    if [ -z "$REAL_IFACE" ]; then
                        REAL_IFACE="%s"
                    fi
                    
                    echo "[INFO] Configuring interface: $REAL_IFACE (MAC: $TARGET_MAC)"
                    
                    # 2. We use cat <<EOF (without quotes) so Bash evaluates $REAL_IFACE
                    cat <<EOF > /etc/sysconfig/network-scripts/ifcfg-$REAL_IFACE
                    """, targetMac, fallbackName));

            // 3. Append the configuration details
            String ifcfgContent = generateCentosIfcfgContent(config);
            scriptBuilder.append(ifcfgContent).append("\n");
            scriptBuilder.append("EOF\n");
        }

        // 4. Restart services and dynamically bring up whatever files we just created
        scriptBuilder.append(String.format("""
                
                
                echo "[INFO] Activating interface: $REAL_IFACE"
                
                if command -v nmcli >/dev/null 2>&1; then
                    nmcli connection reload || true
                    nmcli device connect "$REAL_IFACE" || true
                else
                    timeout 15 ifup "$REAL_IFACE" || true
                fi
                
                ip addr show
                
                """));

        return scriptBuilder.toString();
    }

    private String generateCentosIfcfgContent(VMInterfaceConfigRequest config) {
        StringBuilder sb = new StringBuilder();

        sb.append("TYPE=Ethernet\n");
        sb.append("ONBOOT=yes\n");

        // Output the bash variable here. The outer script evaluates it at runtime.
        sb.append("NAME=$REAL_IFACE\n");
        sb.append("DEVICE=$REAL_IFACE\n");

        if (config.getMac() != null && !config.getMac().isBlank()) {
            sb.append("HWADDR=").append(config.getMac()).append("\n");
        }

        if (config.getIp() != null && !config.getIp().isBlank()) {
            sb.append("BOOTPROTO=none\n");

            if (config.getIp().contains("/")) {
                String[] ipParts = config.getIp().split("/");
                sb.append("IPADDR=").append(ipParts[0]).append("\n");
                sb.append("PREFIX=").append(ipParts[1]).append("\n");
            } else {
                sb.append("IPADDR=").append(config.getIp()).append("\n");
            }

            if (config.getGateway() != null && !config.getGateway().isBlank()) {
                sb.append("GATEWAY=").append(config.getGateway()).append("\n");
            }
        } else {
            // Safe default for empty IPs so the network service doesn't crash waiting for DHCP
            sb.append("BOOTPROTO=none\n");
        }

        if (config.getDnses() != null && !config.getDnses().isEmpty()) {
            for (int i = 0; i < config.getDnses().size(); i++) {
                sb.append("DNS").append(i + 1).append("=").append(config.getDnses().get(i)).append("\n");
            }
        }

        return sb.toString();
    }

    private String generateUbuntuIfcfgContent(List<VMInterfaceConfigRequest> interfaceConfigs) {
        Map<String, Object> root = new LinkedHashMap<>();

        Map<String, Object> network = new LinkedHashMap<>();
        network.put("version", 2);

        Map<String, Object> ethernets = new LinkedHashMap<>();

        for (int i = 0; i < interfaceConfigs.size(); i++) {
            VMInterfaceConfigRequest iface = interfaceConfigs.get(i);
            Map<String, Object> ifaceConfig = new LinkedHashMap<>();

            ifaceConfig.put("match", Map.of("macaddress", iface.getMac()));

            String ifaceName = "eth" + i;
            ifaceConfig.put("addresses", List.of(iface.getIp() + "/24"));

            // Only first interface gets default route
            if (i == 0 && iface.getGateway() != null && !iface.getGateway().isEmpty()) {
                ifaceConfig.put("routes", List.of(Map.of("to", "default", "via", iface.getGateway())));
            }

            ifaceConfig.put("nameservers", Map.of("addresses", iface.getDnses()));

            ethernets.put(ifaceName, ifaceConfig);
        }

        network.put("ethernets", ethernets);
        root.put("network", network);

        // YAML formatting
        DumperOptions options = new DumperOptions();
        options.setIndent(2);
        options.setPrettyFlow(true);
        options.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);

        return new Yaml(options).dump(root);
    }
}
