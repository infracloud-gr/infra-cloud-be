package site.viosmash.infra.service;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.viosmash.infra.agent.NetworkAgentService;
import site.viosmash.infra.agent.Node;
import site.viosmash.infra.dto.request.PortCreateRequest;
import site.viosmash.infra.dto.response.PortResponse;
import site.viosmash.infra.dto.response.SubnetResponse;
import site.viosmash.infra.dto.response.VirtualMachineResponse;
import site.viosmash.infra.entity.*;
import site.viosmash.infra.mq.event.AttachPortEvent;
import site.viosmash.infra.repository.*;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.DeviceType;
import site.viosmash.infra.util.enums.PortType;
import site.viosmash.infra.util.enums.ServerType;
import site.viosmash.infra.util.enums.Status;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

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

    private final ApplicationContext context;

    private final Util util;

    @Transactional
    public Port createNewPort(PortCreateRequest request) {
        if (request.getDeviceType() == DeviceType.VM_INSTANCE.getValue()) {
            return createVMPort(request);
        } else {
            return createRouterPort(request);
        }
    }

    private Port createVMPort(PortCreateRequest request) {
        Subnet subnet = subnetRepository
                .findById(request.getSubnetId())
                .orElseThrow(() -> new IllegalArgumentException("not found subnet: " + request.getSubnetId()));

        String macAddress = util.randomMacAddress().toLowerCase();
        while (portRepository.findOneByKeyword(null, macAddress, null, null, null, null, null, null, null).isPresent()) {
            macAddress = util.randomMacAddress();
        }

        String iface = "_" + UUID.randomUUID().toString().substring(0, 10);
        while (this.portRepository.findOneByKeyword(iface, null, null, null, null, null, null, null, null).isPresent()) {
            iface = "_" + UUID.randomUUID().toString().substring(0, 10);
        }

        Port port = new Port().setSubnetId(request.getSubnetId())
                .setDeviceId(request.getDeviceId())
                .setIface(iface)
                .setDeviceType(DeviceType.VM_INSTANCE.getValue())
                .setPortType(PortType.NORMAL.getValue())
                .setMacAddress(macAddress);
        port.setStatus(request.getStatus() == null ? Status.CREATING.getValue() : request.getStatus());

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

    private Port createRouterPort(PortCreateRequest request) {
        Optional<Port> portOp = portRepository.findOneByKeyword(
                null, null, null, request.getSubnetId(),
                DeviceType.ROUTER.getValue(), request.getDeviceId(), null, null, null
        );

        if (portOp.isPresent()) {
            return portOp.get();
        }

        Router router = this.routerRepository.findById(request.getDeviceId()).orElseThrow(() -> new IllegalArgumentException("not found router with id: " + request.getDeviceId()));
        Subnet subnet = subnetRepository.findById(request.getSubnetId()).orElseThrow(() -> new IllegalArgumentException("not found subnet subnet with id: " + request.getSubnetId()));
        Network network = networkRepository.findById(subnet.getNetworkId()).orElseThrow(() -> new IllegalArgumentException("not found network with id: " + subnet.getNetworkId()));

        String iface = "_" + UUID.randomUUID().toString().substring(0, 10);
        while (this.portRepository.findOneByKeyword(iface, null, null, null, null, null, null, null, null).isPresent()) {
            iface = "_" + UUID.randomUUID().toString().substring(0, 10);
        }
        String mac = util.randomMacAddress();
        while (this.portRepository.findOneByKeyword(null, mac, null, null, null, null, null, null, null).isPresent()) {
            mac = util.randomMacAddress();
        }
        String prefixSubnet = subnet.getCidr().split("/")[1];

        Port port = new Port().setMacAddress(mac)
                .setIface(iface).setDeviceId(request.getDeviceId())
                .setDeviceType(DeviceType.ROUTER.getValue())
                .setPortType(PortType.NORMAL.getValue())
                .setIp(subnet.getGatewayIp())
                .setSubnetId(request.getSubnetId());
        port.setStatus(request.getStatus() == null ? Status.CREATING.getValue() : request.getStatus());
        this.portRepository.save(port);

        AttachPortEvent event = AttachPortEvent.builder()
                .portId(port.getId())
                .routerName(router.getInstanceName())
                .ovsNetworkName(network.getOvsName())
                .vlanId(subnet.getVlanId())
                .ipCidr(String.format("%s/%s", subnet.getGatewayIp(), prefixSubnet))
                .build();
        context.publishEvent(event);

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

    public void attachNewRouterPort(String routerId, String subnetId) {
        Router router = this.routerRepository.findById(routerId).orElseThrow(() -> new IllegalArgumentException("Không tìm thấy router"));

        SubnetResponse subnet = this.subnetRepository.findOneById(subnetId);
        if (subnet == null) {
            throw new IllegalArgumentException("Không tìm thấy subnet");
        }

        Port ePort = this.portRepository.findOneByKeyword(null, null, null, subnetId, DeviceType.ROUTER.getValue(), routerId, null, null, null)
                .orElse(null);
        if (ePort != null) {
            throw new IllegalArgumentException("Subnet này đã có trong router rồi");
        }

        List<Server> computeServers = serverRepository.findAllByKeyword(ServerType.COMPUTE.getValue(), null, Status.ACTIVE.getValue());
        String iface = "_" + UUID.randomUUID().toString().substring(0, 10);
        while (this.portRepository.findOneByKeyword(iface, null, null, null, null, null, null, null, null).isPresent()) {
            iface = "_" + UUID.randomUUID().toString().substring(0, 10);
        }
        String mac = util.randomMacAddress();
        while (this.portRepository.findOneByKeyword(null, mac, null, null, null, null, null, null, null).isPresent()) {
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
                    subnet.getNetworkOvs()
            );
        }
    }

    @Transactional
    public void detachPort(String portId) {
        Port port = this.portRepository.findOneByKeyword(null, null, null, null, null, null, null, portId, null)
                .orElseThrow(() -> new IllegalArgumentException("not found port with id: " + portId));

        if (port.getDeviceType() == DeviceType.ROUTER.getValue()) {
            detachRouterPort(port);
        } else {
            detachVmPort(port);
        }
        this.portRepository.delete(port);
    }

    private void detachVmPort(Port port) {
        String command = String.format("""
                virsh detach-interface \\
                    --domain %s \\
                    --type bridge \\
                    --mac %s \\
                    --live
                virsh detach-interface \\
                    --domain %s \\
                    --type network \\
                    --mac %s \\
                    --config
                """, port.getDeviceId(), port.getMacAddress(), port.getDeviceId(), port.getMacAddress());

        VirtualMachineResponse vm = virtualMachineRepository.findOneById(port.getDeviceId()).orElseThrow(() -> new IllegalArgumentException("not found vm with id: " + port.getDeviceId()));
        sshService.executeCommand(util.copy(vm.getComputeServer(), Node.class), command);
    }

    private void detachRouterPort(Port port) {
        Router router = this.routerRepository.findById(port.getDeviceId())
                .orElseThrow(() -> new IllegalArgumentException("not found router with id: " + port.getDeviceId()));
        List<Server> servers = this.serverRepository.findAllByKeyword(ServerType.COMPUTE.getValue(), null, Status.ACTIVE.getValue());
        for (Server server : servers) {
            networkAgentService.removePortRouter(
                    util.copy(server, Node.class),
                    router.getInstanceName(),
                    port.getIface(),
                    "ovs-" + port.getIface()
            );
        }
    }

    @Transactional
    public void attachNewVMPort(String vmId, String subnetId) {
        boolean isExistPortInSubnet = this.portRepository.findOneByKeyword(null, null, null, subnetId, DeviceType.VM_INSTANCE.getValue(), vmId, null, null, null).isPresent();
        if (isExistPortInSubnet) {
            throw new IllegalArgumentException("Máy ảo đã sử dụng subnet này, vui lòng chọn subnet khác");
        }

        Subnet attachSubnet = subnetRepository
                .findById(subnetId)
                .orElseThrow(() -> new IllegalArgumentException("not found subnet with id: " + subnetId));

        PortCreateRequest request = PortCreateRequest.builder()
                .deviceId(vmId)
                .subnetId(attachSubnet.getId())
                .deviceType(DeviceType.VM_INSTANCE.getValue())
                .status(Status.CREATING.getValue())
                .build();
        Port newPort = createVMPort(request);

        Network network = networkRepository.findById(attachSubnet.getNetworkId())
                .orElseThrow(() -> new IllegalArgumentException("not found network with id: " + attachSubnet.getNetworkId()));

        Router router = this.routerRepository
                .findByNetworkId(network.getId())
                .orElseThrow(() -> new IllegalArgumentException("not found router with router for network: " + network.getId()));

        AttachPortEvent event = AttachPortEvent.builder()
                .portId(newPort.getId())
                .libvirtNetworkName(network.getLibvirtNetworkName())
                .ovsNetworkName(network.getOvsName())
                .vlanId(attachSubnet.getVlanId())
                .routerName(router.getInstanceName())
                .build();
        context.publishEvent(event);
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

    public Boolean validateExistIp(String ip, String subnetId) {
        return portRepository.findOneByKeyword(null, null, ip, subnetId, null, null, null, null, null).isPresent();
    }
}