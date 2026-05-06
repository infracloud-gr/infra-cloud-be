package site.viosmash.infra.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.viosmash.infra.dto.request.PortForwardingRequest;
import site.viosmash.infra.entity.Port;
import site.viosmash.infra.entity.PortForwarding;
import site.viosmash.infra.entity.Router;
import site.viosmash.infra.repository.*;

import java.io.IOException;
import java.io.InputStream;

@Service
@RequiredArgsConstructor
public class PortForwardingService {

    private final PortRepository portRepository;

    private final PortForwardingRepository portForwardingRepository;

    private final VirtualMachineApi virtualMachineApi;

    private final SshService sshService;

    private final RouterRepository routerRepository;

    private final SubnetRepository subnetRepository;

    private final NetworkRepository networkRepository;

    @Transactional
    public void create(PortForwardingRequest req) {

        VirtualMachineDTO vm = virtualMachineApi.findById(req.getVmId());
        boolean isExists = portForwardingRepository.findByComputeServerIdAndServerPort(
                vm.getComputeServer().getId(),
                req.getServerPort()
        ).isPresent();

        if(isExists) {
            throw new ServiceException(500, "Port: " + req.getServerPort() + " had been used");
        }


        PortForwarding portForwarding = new PortForwarding();
        portForwarding.setServerPort(req.getServerPort());
        portForwarding.setVmPort(req.getVmPort());
        portForwarding.setVmId(req.getVmId());
        portForwarding.setComputeServerId(vm.getComputeServer().getId());

        String scriptPath = "scripts/port-forwarding.sh";
        InputStream localScriptStream = PortForwardingService.class
                .getClassLoader()
                .getResourceAsStream(scriptPath);
        /**
         * HOST_PORT=$1
         * VM_PORT=$2
         * ROUTER_NAME=$3
         * ROUTER_IP=$4
         * VM_IP=$5
         */
        Subnet subnet = subnetRepository.findById(vm.getSubnetId()).orElseThrow(() -> exception(404, "not found subnet"));
        Network network = networkRepository.findById(subnet.getNetworkId()).orElseThrow(() -> exception(404, "not found network"));

        Router router = this.routerRepository.findByNetworkId(network.getId())
                .orElseThrow(() -> new ServiceException(404, "not found router code for network: " + network.getId()));

        PortRespVO port = portRepository.findAllByKeyword(
                        router.getId(),
                        DeviceEnum.ROUTER.getValue()
                ).stream().filter(p -> p.getPortType() == PortType.NAT.getValue()).findFirst()
                .orElseThrow(() -> exception(404, "nat setup not implemented yet"));


        String parameters = String.format(
                "%d %d %s %s %s",
                req.getServerPort(),
                req.getVmPort(),
                router.getInstanceName(),
                port.getIp(),
                vm.getIp()
        );


        try {
            sshService.executeScript(ObjectUtils.copy(vm.getComputeServer(), Node.class), localScriptStream, parameters, UUID.randomUUID() + "-create-port-forwarding.sh");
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
        PortForwarding portForwarding = this.portForwardingRepository.findById(id).orElseThrow(() -> exception(404, "Không tìm thấy chuyển tiếp cổng với id: " + id));
        Router router = routerRepository.findById(portForwarding.getRouterId()).get();
        VirtualMachineDTO vm = virtualMachineApi.findById(portForwarding.getVmId());
        Port port = portRepository.findById(portForwarding.getRouterPortId()).get();
        String parameters = String.format(
                "%d %d %s %s %s",
                portForwarding.getServerPort(),
                portForwarding.getVmPort(),
                router.getInstanceName(),
                port.getIp(),
                vm.getIp()
        );

        try {
            String scriptPath = "scripts/port-forwarding-delete.sh";
            InputStream localScriptStream = PortForwardingService.class
                    .getClassLoader()
                    .getResourceAsStream(scriptPath);
            sshService.executeScript(ObjectUtils.copy(vm.getComputeServer(), Node.class), localScriptStream, parameters, UUID.randomUUID() + "-delete-port-forwarding.sh");
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        portForwardingRepository.delete(portForwarding);
    }
}