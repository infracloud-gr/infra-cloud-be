package site.viosmash.infra.service;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;
import site.viosmash.infra.agent.NetworkAgentService;
import site.viosmash.infra.agent.Node;
import site.viosmash.infra.dto.request.VMInterfaceConfigRequest;
import site.viosmash.infra.dto.response.PortResponse;
import site.viosmash.infra.dto.response.VirtualMachineResponse;
import site.viosmash.infra.entity.*;
import site.viosmash.infra.repository.*;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.DeviceType;
import site.viosmash.infra.util.enums.PortType;
import site.viosmash.infra.util.enums.ServerType;
import site.viosmash.infra.util.enums.Status;

import java.nio.charset.StandardCharsets;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class PortService {

    private final NetworkRepository networkRepository;

    private final RouterRepository routerRepository;

    @Getter
    private final PortRepository portRepository;

    private final NetworkAgentService networkAgentService;

    private final SubnetRepository subnetRepository;

    private final ServerRepository serverRepository;

    private final VirtualMachineRepository virtualMachineRepository;

    private final SshService sshService;

    private final Util util;

    public Port createVMPort(String subnetId, String vmId) {

        Subnet subnet = subnetRepository.findById(subnetId).orElseThrow(() -> new IllegalArgumentException("not found subnet: " + subnetId));

        String macAddress = util.randomMacAddress().toLowerCase();
        while (portRepository.findOneByKeyword(null, macAddress, null, null, null, null, null).isPresent()) {
            macAddress = util.randomMacAddress();
        }

        String iface = "_" + UUID.randomUUID().toString().substring(0, 10);
        while (this.portRepository.findOneByKeyword(iface, null, null, null, null, null, null).isPresent()) {
            iface = "_" + UUID.randomUUID().toString().substring(0, 10);
        }

        Port port = new Port().setSubnetId(subnetId)
                .setDeviceId(vmId)
                .setIface(iface)
                .setDeviceType(DeviceType.VM_INSTANCE.getValue())
                .setPortType(PortType.NORMAL.getValue())
                .setMacAddress(macAddress);

        try {
            List<String> usableIpsInRange = util.getUsableIpsInRange(subnet.getCidr(), subnet.getStartIp(), subnet.getEndIp());
            for (String usuableIp : usableIpsInRange) {
                if (!validateExistIp(usuableIp, subnet.getId())) {
                    if (usuableIp.isEmpty()) {
                        throw new IllegalArgumentException(String.format("Ran out for this subnet: (%s)[%s]", subnet.getId(), subnet.getCidr()));
                    }
                    log.info("ip address: {}", usuableIp);
                    port.setIp(usuableIp);
                    break;
                }
            }

        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }

        this.portRepository.save(port);

        return port;
    }

    @Transactional
    public Port createRouterPort(String subnetId, String routerId) {
        Optional<Port> portOp = portRepository.findOneByKeyword(
                null, null, null, subnetId,
                DeviceType.ROUTER.getValue(), routerId, null
        );

        if (portOp.isPresent()) {
            return portOp.get();
        }

        Router router = this.routerRepository.findById(routerId).orElseThrow(() -> new IllegalArgumentException("not found router with id: " + routerId));
        Subnet subnet = subnetRepository.findById(subnetId).orElseThrow(() -> new IllegalArgumentException("not found subnet subnet with id: " + subnetId));
        Network network = networkRepository.findById(subnet.getNetworkId()).orElseThrow(() -> new IllegalArgumentException("not found network with id: " + subnet.getNetworkId()));

        List<Server> computeServers = serverRepository.findAllByKeyword(ServerType.COMPUTE.getValue(), null, Status.ACTIVE.getValue());
        String iface = "_" + UUID.randomUUID().toString().substring(0, 10);
        while (this.portRepository.findOneByKeyword(iface, null, null, null, null, null, null).isPresent()) {
            iface = "_" + UUID.randomUUID().toString().substring(0, 10);
        }
        String mac = util.randomMacAddress();
        while (this.portRepository.findOneByKeyword(null, mac, null, null, null, null, null).isPresent()) {
            mac = util.randomMacAddress();
        }
        String prefixSubnet = subnet.getCidr().split("/")[1];

        Port port = new Port().setMacAddress(mac)
                .setIface(iface).setDeviceId(routerId)
                .setDeviceType(DeviceType.ROUTER.getValue())
                .setPortType(PortType.NORMAL.getValue())
                .setIp(subnet.getGatewayIp())
                .setSubnetId(subnetId);
        this.portRepository.save(port);

        for (Server server : computeServers) {

            networkAgentService.attachPortRouter(
                    util.copy(server, Node.class),
                    iface, mac, "ovs-" + iface,
                    router.getInstanceName(),
                    String.format("%s/%s", subnet.getGatewayIp(), prefixSubnet),
                    subnet.getVlanId(),
                    network.getOvsName()
            );
        }
        return port;
    }

    public List<PortResponse> getList(String deviceId, Integer deviceType) {
        return this.portRepository.findAllByKeyword(deviceId, deviceType, null);
    }

    @Transactional
    public void delete(String portId) {
        Port port = this.portRepository.findById(portId)
                .orElseThrow(() -> new IllegalArgumentException("not found port with id: " + portId));

        this.portRepository.deleteById(portId);

        if (port.getDeviceType() == DeviceType.ROUTER.getValue()) {
            deletePortRouter(port);
        } else {

        }
    }

    @Transactional
    public void attachNewVMPort(String vmId, String subnetId) {
        VirtualMachineResponse vm = virtualMachineRepository
                .findOneById(vmId)
                .orElseThrow(() -> new IllegalArgumentException("not found vm with id" + vmId));

        List<VMInterfaceConfigRequest> ifaceConfigs = new ArrayList<>();
        List<PortResponse> ports = portRepository.findAllByKeyword(
                vm.getId(),
                DeviceType.VM_INSTANCE.getValue(),
                null
        );

        if (!ports.isEmpty()) {
            for (PortResponse port : ports) {
                ifaceConfigs.add(new VMInterfaceConfigRequest()
                        .setIp(port.getIp())
                        .setOvs(port.getNetworkOvsName())
                        .setMac(port.getMacAddress())
                        .setVlanId(port.getVlanId())
                        .setGateway(port.getGateway())
                        .setName(port.getIface())
                        .setDnses(port.getDomainNameServers()));
            }
        }

        Node node = util.copy(vm.getComputeServer(), Node.class);

        Subnet attachSubnet = subnetRepository
                .findById(subnetId)
                .orElseThrow(() -> new IllegalArgumentException("not found subnet with id: " + subnetId));

        Port newPort = createVMPort(attachSubnet.getId(), vmId);


        Network network = networkRepository.findById(attachSubnet.getNetworkId())
                .orElseThrow(() -> new IllegalArgumentException("not found network with id: " + attachSubnet.getNetworkId()));

        VMInterfaceConfigRequest attachedInterface = new VMInterfaceConfigRequest()
                .setOvs(network.getOvsName())
                .setDnses(attachSubnet.getDnsNameServers())
                .setMac(newPort.getMacAddress()).setVlanId(attachSubnet.getVlanId())
                .setGateway(attachSubnet.getGatewayIp()).setName(newPort.getIface())
                .setIp(newPort.getIp());
        ifaceConfigs.add(attachedInterface);

        Router router = this.routerRepository
                .findByNetworkId(network.getId())
                .orElseThrow(() -> new IllegalArgumentException("not found router with router for network: " + network.getId()));

        //create new interface
        sshService.executeCommand(node, String.format("""
                        virsh attach-interface \\
                          --domain %s \\
                          --type network \\
                          --source %s \\
                          --model virtio \\
                          --mac %s \\
                          --config --live
                        
                        OVS_PORT=$(sudo virsh domiflist %s | awk '$5=="%s" {print $1}')
                        ovs-vsctl set port "$OVS_PORT" tag=%d
                        """,
                vm.getId(), network.getLibvirtNetworkName(), newPort.getMacAddress(),
                vm.getId(), newPort.getMacAddress(), attachSubnet.getVlanId()));

        reinitVMInstanceNetwork(ifaceConfigs, node, vm, router.getInstanceName());
    }

    private void reinitVMInstanceNetwork(List<VMInterfaceConfigRequest> ifaceConfigs,
                                         Node node,
                                         VirtualMachineResponse vm,
                                         String networkRouter) {
        String netPlan = generateNetworkConfigContentYml(ifaceConfigs);

        String innerScript = String.format("""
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


        String base64Script = Base64.getEncoder()
                .encodeToString(innerScript.getBytes(StandardCharsets.UTF_8));

        String finalCommand = String.format(
                "ip netns exec %s sshpass -p '%s' ssh -o StrictHostKeyChecking=no root@%s " +
                        "\"echo '%s' | base64 -d | bash\"",
                networkRouter,
                vm.getPassword(),
                vm.getIp(),
                base64Script
        );

        sshService.executeCommand(node, finalCommand);
    }

    public void detachVMPort(String portId) {

    }

    private void deletePortRouter(Port port) {
        Router router = this.routerRepository.findById(port.getDeviceId())
                .orElseThrow(() -> new IllegalArgumentException("not found router with id: " + port.getDeviceId()));

        List<Server> servers = serverRepository.findAllByKeyword(
                ServerType.COMPUTE.getValue(),
                null,
                Status.ACTIVE.getValue()
        );

        for (Server server : servers) {
            networkAgentService.removePortRouter(
                    util.copy(server, Node.class),
                    router.getInstanceName(),
                    port.getIface(),
                    "ovs-" + port.getIface()
            );
        }

    }


    private String generateNetworkConfigContentYml(List<VMInterfaceConfigRequest> interfaceConfigs) {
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

    public Boolean validateExistIp(String ip, String subnetId) {
        return portRepository.findOneByKeyword(null, null, ip, subnetId, null, null, null).isPresent();
    }
}