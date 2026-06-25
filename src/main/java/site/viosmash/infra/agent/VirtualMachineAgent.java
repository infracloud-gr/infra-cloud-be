package site.viosmash.infra.agent;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationContext;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import site.viosmash.infra.dto.request.VirtualMachineInstanceCreateRequest;
import site.viosmash.infra.mq.event.VmCreatedEvent;
import site.viosmash.infra.service.SshService;
import site.viosmash.infra.util.enums.Constant;
import site.viosmash.infra.util.enums.OperatingSystemType;
import site.viosmash.infra.util.enums.Status;

import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

/**
 * @author Nguyen Quang Phu
 * @since 06/09/2025
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class VirtualMachineAgent {

    @Getter
    private final SshService sshService;

    private final ApplicationContext context;

    @Async("taskExecutor")
    public void createInstance(Node node, VirtualMachineInstanceCreateRequest request) {
        VmCreatedEvent event = new VmCreatedEvent().setId(request.getId());
        try {
            InputStream localScriptStream = VirtualMachineAgent.class
                    .getClassLoader()
                    .getResourceAsStream(request.getOs() == OperatingSystemType.UBUNTU.getValue()
                            ? Constant.VM_CREATE_UBUNTU_SCRIPT
                            : request.getOs() == OperatingSystemType.CENTOS.getValue()
                                ? Constant.VM_CREATE_CENTOS_SCRIPT : Constant.VM_CREATE_DEBIAN_SCRIPT);
            String parameters = String.format(
                    "%s %s %s %d %d %s %s %s %s %s %d %s %d %s %s %s",
                    request.getId(),
                    request.getName(),
                    request.getPassword(),
                    request.getRam() * 1024,
                    request.getVCpu(),
                    request.getCloudImagePath(),
                    request.getMac(),
                    request.getIp(),
                    request.getGateway(),
                    request.getDomainNameServers().get(0),
                    request.getVlanId(),
                    request.getLibvirtNetwork(),
                    request.getRootDisk(),
                    request.getOsVariant(),
                    request.getCidr(),
                    request.getTemplate()
            );


            String result = sshService.executeScript(node, localScriptStream, parameters, String.format("setup-vm-%s.sh", OperatingSystemType.of(request.getOs()).name().toLowerCase()));
            log.info("[success][VirtualMachineAgent][createInstance](vmInstanceProperties: {})(result: {})", request, result);
            if (result.contains("STATUS:SUCCESS")) {
                event.setStatus(Status.ACTIVE.getValue());
            } else {
                event.setStatus(Status.FAILED.getValue());
            }
        } catch (Exception ex) {
            log.error("[error][VirtualMachineAgent][createInstance](vmInstanceProperties: {})", request);
            event.setStatus(Status.FAILED.getValue());
        } finally {
            context.publishEvent(event);
        }
    }

    @Async("taskExecutor")
    public void deleteInstance(Node node, String instanceName) {
        String command = String.format("""
                virsh destroy <vm> || true
                virsh undefine <vm> --remove-all-storage || true
                """, instanceName, instanceName);

        sshService.executeCommand(node, command);
    }

    @Async
    public void shutdownInstance(Node computeNode,
                                 String instanceName) {
        String command = "virsh destroy " + instanceName;
        sshService.executeCommand(computeNode, command);
    }

    public String attachVolume(Node computeNode, String instanceName, String volumePath) {
        return null;
    }

    @Async("taskExecutor")
    public void startInstance(Node node, String instanceName) {
        String command = String.format("virsh start %s || true", instanceName);

        sshService.executeCommand(node, command);
    }

    @Async("taskExecutor")
    public void updateConfig(Node node, InputStream localScriptStream, String instanceName, int cpu, int mem, int disk) throws IOException {
        String params = String.format("%s %d %d %d", instanceName, cpu, mem, disk);

        sshService.executeScript(node, localScriptStream, params, "update-config-" + UUID.randomUUID() + ".sh");
    }

    @Async("taskExecutor")
    public void updateConfig(Node node, InputStream localScriptStream, String instanceName, int cpu, int mem, int disk, String storageServerPath) throws IOException {
        String params = String.format("%s %d %d %d %s", instanceName, cpu, mem, disk, storageServerPath);
        sshService.executeScript(node, localScriptStream, params, "update-config-" + UUID.randomUUID() + ".sh");
    }

    @Async("taskExecutor")
    public void updateConfig(Node node, InputStream localScriptStream, String instanceName, int cpu, int mem, int disk, String storageServerPath, String computeServerHostname) throws IOException {
        String params = String.format("""
                     %s %d %d %d %s
                """, instanceName, cpu, mem, disk, storageServerPath);

        sshService.executeScript(node, localScriptStream, params, "update-config-" + UUID.randomUUID() + ".sh");
    }
}