package site.viosmash.infra.service;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.viosmash.infra.agent.Node;
import site.viosmash.infra.dto.request.PortForwardingRequest;
import site.viosmash.infra.dto.response.VirtualMachineResponse;
import site.viosmash.infra.entity.*;
import site.viosmash.infra.repository.*;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.Constant;
import site.viosmash.infra.util.enums.DeviceType;
import site.viosmash.infra.util.enums.PortType;
import site.viosmash.infra.util.enums.Status;

import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PortForwardingService {

    @Getter
    private final PortRepository portRepository;

    @Getter
    private final PortForwardingRepository portForwardingRepository;

    @Getter
    private final VirtualMachineRepository virtualMachineRepository;

    private final SshService sshService;

    @Getter
    private final RouterRepository routerRepository;

    private final Util util;

    @Transactional
    public PortForwarding create(PortForwardingRequest req) {

        VirtualMachineResponse vm = virtualMachineRepository.findOneById(req.getVmId()).orElseThrow(() -> new IllegalArgumentException("not found vm with id: " + req.getVmId()));

        boolean isExists = portForwardingRepository.findOneByKeyword(
                vm.getComputeServer().getId(), req.getServerPort(), null, null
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
        Router router = this.routerRepository.findBySubnetId(vm.getSubnetId()).orElseThrow(() -> new IllegalArgumentException("not found router by subnet id: " + vm.getSubnetId()));

        Port port = portRepository.findOneByKeyword(
                        null, null, null, null,
                        DeviceType.ROUTER.getValue(), router.getId(), PortType.NAT.getValue(), null, null)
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
        portForwarding.setStatus(req.getStatus() == null ? Status.ACTIVE.getValue() : req.getStatus());
        return this.portForwardingRepository.save(portForwarding);
    }

    public Page<PortForwarding> getList(Pageable pageable, String vmId) {
        return this.portForwardingRepository.findAllByKeyword(pageable, vmId);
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