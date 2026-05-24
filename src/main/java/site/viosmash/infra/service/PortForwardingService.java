package site.viosmash.infra.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import site.viosmash.infra.agent.Node;
import site.viosmash.infra.dto.request.PortForwardingRequest;
import site.viosmash.infra.dto.response.PortResponse;
import site.viosmash.infra.dto.response.VirtualMachineResponse;
import site.viosmash.infra.entity.*;
import site.viosmash.infra.repository.*;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.Constant;
import site.viosmash.infra.util.enums.DeviceType;
import site.viosmash.infra.util.enums.PortType;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PortForwardingService {

    private final PortRepository portRepository;

    private final PortForwardingRepository portForwardingRepository;

    private final VirtualMachineRepository virtualMachineRepository;

    private final SshService sshService;

    private final RouterRepository routerRepository;

    private final SubnetRepository subnetRepository;

    private final NetworkRepository networkRepository;

    private final Util util;

    @Transactional
    public void create(PortForwardingRequest req) {

        VirtualMachineResponse vm = virtualMachineRepository.findOneById(req.getVmId()).orElseThrow(() -> new IllegalArgumentException("not found vm with id: " + req.getVmId()));

        boolean isExists = portForwardingRepository.findByComputeServerIdAndServerPort(
                vm.getComputeServer().getId(),
                req.getServerPort()
        ).isPresent();

        if (isExists) {
            throw new IllegalArgumentException("Port: " + req.getServerPort() + " had been used");
        }


        PortForwarding portForwarding = new PortForwarding();
        portForwarding.setServerPort(req.getServerPort());
        portForwarding.setVmPort(req.getVmPort());
        portForwarding.setVmId(req.getVmId());
        portForwarding.setComputeServerId(vm.getComputeServer().getId());

        InputStream localScriptStream = PortForwardingService.class
                .getClassLoader()
                .getResourceAsStream(Constant.PORT_FORWARDING_SCRIPT);
        /**
         * HOST_PORT=$1
         * VM_PORT=$2
         * ROUTER_NAME=$3
         * ROUTER_IP=$4
         * VM_IP=$5
         */
        Subnet subnet = subnetRepository.findById(vm.getSubnetId()).orElseThrow(() -> new IllegalArgumentException("not found subnet with id: " + vm.getSubnetId()));
        Network network = networkRepository.findById(subnet.getNetworkId()).orElseThrow(() -> new IllegalArgumentException("not found network with id: " + subnet.getNetworkId()));

        Router router = this.routerRepository.findByNetworkId(network.getId()).orElseThrow(() -> new IllegalArgumentException("not found router by network id: " + network.getId()));

        Port port = portRepository.findOneByKeyword(
                        null, null, null, null,
                        DeviceType.ROUTER.getValue(), router.getId(), PortType.NAT.getValue())
                .orElseThrow(() -> new IllegalArgumentException("Nat chưa được cài đặt, vui lòng cài đặt trước"));

        String parameters = String.format(
                "%d %d %s %s %s",
                req.getServerPort(),
                req.getVmPort(),
                router.getInstanceName(),
                port.getIp(),
                vm.getIp()
        );


        try {
            sshService.executeScript(
                    util.copy(vm.getComputeServer(), Node.class),
                    localScriptStream,
                    parameters,
                    UUID.randomUUID() + "-create-port-forwarding.sh");
        } catch (IOException e) {
            throw new RuntimeException(e);
        }

        portForwarding.setRouterId(router.getId());
        portForwarding.setRouterPortId(port.getId());
        this.portForwardingRepository.save(portForwarding);
    }

    public Page<PortForwarding> getList(Pageable pageable, String vmId) {
        return this.portForwardingRepository.findAllByVmId(pageable, vmId);
    }

    public void delete(String id) {
        PortForwarding portForwarding = this.portForwardingRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chuyển tiếp cổng với id: " + id));
        Router router = routerRepository.findById(portForwarding.getRouterId()).get();

        VirtualMachineResponse vm = virtualMachineRepository.findOneById(portForwarding.getVmId()).orElseThrow(() -> new IllegalArgumentException("not found vm with id: " + portForwarding.getVmId()));
        Port port = portRepository.findById(portForwarding.getRouterPortId()).orElseThrow(() -> new IllegalArgumentException("not found port with id: " + portForwarding.getRouterPortId()));

        String parameters = String.format(
                "%d %d %s %s %s",
                portForwarding.getServerPort(),
                portForwarding.getVmPort(),
                router.getInstanceName(),
                port.getIp(),
                vm.getIp()
        );

        try {
            InputStream localScriptStream = PortForwardingService.class
                    .getClassLoader()
                    .getResourceAsStream(Constant.PORT_FORWARDING_DELETE_SCRIPT);

            sshService.executeScript(
                    util.copy(vm.getComputeServer(), Node.class),
                    localScriptStream,
                    parameters,
                    UUID.randomUUID() + "-delete-port-forwarding.sh");
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        portForwardingRepository.delete(portForwarding);
    }
}