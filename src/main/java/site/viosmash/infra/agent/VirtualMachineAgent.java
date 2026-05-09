package site.viosmash.infra.agent;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import site.viosmash.infra.dto.request.VirtualMachineInstanceCreateRequest;
import site.viosmash.infra.service.SshService;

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

    @Async("taskExecutor")
    public void createInstance(Node node,
                               VirtualMachineInstanceCreateRequest request,
                               Executioner successExecution,
                               Executioner failedExecution) {
        log.info("Thread: {}", Thread.currentThread().getName());
        try {
            String scriptPath = "scripts/createInstance.sh";
            InputStream localScriptStream = VirtualMachineAgent.class
                    .getClassLoader()
                    .getResourceAsStream(scriptPath);
            String parameters = String.format(
                    "%s %s %s %d %d %s %s %s %s %s \"%s\" %d %s %d %s",
                    request.getId(),
                    request.getName(),
                    request.getPassword(),
                    request.getRam() * 1024,
                    request.getVCpu(),
                    request.getCloudImagePath(),
                    request.getRootDiskPath(),
                    request.getMac(),
                    request.getIp(),
                    request.getGateway(),
                    request.getDomainNameServers().get(0),
                    request.getVlanId(),
                    request.getLibvirtNetwork(),
                    request.getRootDisk(),
                    request.getStorageServerId()
            );


            String result = sshService.executeScript(node, localScriptStream, parameters, "setup-vm.sh");
            if (successExecution != null) {
                successExecution.execute();
            }
            log.info("[success][VirtualMachineAgent][createInstance](vmInstanceProperties: {})(result: {})", request, result);
        } catch (Exception ex) {
            if (failedExecution != null) {
                failedExecution.execute();
            }
            log.error("[error][VirtualMachineAgent][createInstance](vmInstanceProperties: {})", request);
            throw new RuntimeException(ex);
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

    public String attachVolume(Node computeNode,
                               String instanceName,
                               String volumePath) {
        return null;
    }

    @Async("taskExecutor")
    public void startInstance(Node node, String instanceName) {
        String command = String.format("""
                virsh start %s || true
                """, instanceName);

        sshService.executeCommand(node, command);
    }

    @Async("taskExecutor")
    public void updateConfig(Node node, InputStream localScriptStream, String instanceName, int cpu, int mem, int disk) throws IOException {
        String params = String.format("""
             %s %d %d %d
        """, instanceName, cpu, mem, disk);
        log.info("Parameter[UpdateConfig]: {}", params);
        sshService.executeScript(
                node,
                localScriptStream, params, "update-config-" + UUID.randomUUID() + ".sh");
    }

    @Async("taskExecutor")
    public void updateConfig(Node node, InputStream localScriptStream, String instanceName, int cpu, int mem, int disk, String storageServerPath) throws IOException {
        String params = String.format("""
             %s %d %d %d %s
        """, instanceName, cpu, mem, disk, storageServerPath);
        String message = sshService.executeScript(
                node,
                localScriptStream, params, "update-config-" + UUID.randomUUID() + ".sh");

        log.info("message: {}", message);
    }

    @Async("taskExecutor")
    public void updateConfig(Node node, InputStream localScriptStream, String instanceName, int cpu, int mem, int disk, String storageServerPath, String computeServerHostname) throws IOException {
        String params = String.format("""
             %s %d %d %d %s
        """, instanceName, cpu, mem, disk, storageServerPath);
        sshService.executeScript(
                node,
                localScriptStream, params, "update-config-" + UUID.randomUUID() + ".sh");
    }
}