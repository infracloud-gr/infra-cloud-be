package site.viosmash.infra.mq.listener;

import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import site.viosmash.infra.dto.request.VolumeCreatedRequest;
import site.viosmash.infra.entity.Port;
import site.viosmash.infra.entity.Server;
import site.viosmash.infra.entity.VirtualMachine;
import site.viosmash.infra.entity.Volume;
import site.viosmash.infra.mq.event.VmCreatedEvent;
import site.viosmash.infra.repository.PortRepository;
import site.viosmash.infra.repository.ServerRepository;
import site.viosmash.infra.repository.VirtualMachineRepository;
import site.viosmash.infra.repository.VolumeRepository;
import site.viosmash.infra.util.enums.DeviceType;
import site.viosmash.infra.util.enums.Status;

@Component
@RequiredArgsConstructor
public class VmCreatedListener {

    private final VirtualMachineRepository virtualMachineRepository;

    private final VolumeRepository volumeRepository;

    private final PortRepository portRepository;

    private final ServerRepository serverRepository;

    @EventListener
    public void listen(VmCreatedEvent event) {
        VirtualMachine virtualMachine = this.virtualMachineRepository
                .findById(event.getId())
                .orElseThrow(() -> new IllegalArgumentException("not found vm with id: " + event.getId()));

        if (event.getStatus() == Status.FAILED.getValue()) {
            volumeRepository.deleteAllByVirtualMachineId(event.getId());
            portRepository.deleteAllByDeviceIdAndDeviceType(event.getId(), DeviceType.VM_INSTANCE.getValue());

            Server server = serverRepository.findById(virtualMachine.getServerId()).orElse(null);
            if (server != null) {
                server.setUsedCpu(server.getUsedCpu() - virtualMachine.getVcpu());
                server.setUsedRam(server.getUsedRam() - virtualMachine.getRam());
                serverRepository.save(server);
            }
        } else {
            virtualMachine.setStatus(event.getStatus());
            this.virtualMachineRepository.save(virtualMachine);
        }
    }
}
