package site.viosmash.infra.agent;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import site.viosmash.infra.dto.request.VirtualMachineInstanceCreateRequest;
import site.viosmash.infra.entity.Server;
import site.viosmash.infra.repository.ServerRepository;
import site.viosmash.infra.service.SshService;
import site.viosmash.infra.util.enums.Constant;
import site.viosmash.infra.util.enums.OperatingSystemType;

import java.io.InputStream;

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

    public String create(Node node, VirtualMachineInstanceCreateRequest request) {
        try {
            InputStream localScriptStream = VirtualMachineAgent.class
                    .getClassLoader()
                    .getResourceAsStream(request.getOs() == OperatingSystemType.UBUNTU.getValue()
                            ? Constant.VM_CREATE_UBUNTU_SCRIPT
                            : request.getOs() == OperatingSystemType.CENTOS.getValue()
                            ? Constant.VM_CREATE_CENTOS_SCRIPT : Constant.VM_CREATE_DEBIAN_SCRIPT);
            String parameters = String.format(
                    "%s %s %s %d %d %s %s %s %s %s %d %s %s %s \"%s\" %s",
                    request.getId(),
                    request.getName(),
                    request.getPassword(),
                    request.getRam() * 1024,
                    request.getVCpu(),
                    request.getMac(),
                    request.getIp(),
                    request.getGateway(),
                    request.getDomainNameServers().get(0),
                    request.getLibvirtNetwork(),
                    request.getRootDisk(),
                    request.getOsVariant(),
                    request.getCidr(),
                    request.getTemplate(),
                    request.getSshPublicKey(),
                    request.getCephMonitors()
            );

            String result = sshService.executeScript(node, localScriptStream, parameters, String.format("setup-vm-%s.sh", OperatingSystemType.of(request.getOs()).name().toLowerCase()));
            log.debug("[success][VirtualMachineAgent][createInstance](vmInstanceProperties: {})(result: {})", request, result);
            return result;
        } catch (Exception ex) {
            ex.printStackTrace();
            return "STATUS:ERROR";
        }
    }

    public void delete(Node node, String instanceName) {
        String command = String.format("""
                virsh destroy %s || true
                virsh undefine %s || true
                """, instanceName, instanceName);
        sshService.executeCommand(node, command);
    }

    @Async
    public void shutdown(Node computeNode,
                         String instanceName) {
        String command = "virsh destroy " + instanceName;
        sshService.executeCommand(computeNode, command);
    }

    @Async("taskExecutor")
    public void start(Node node, String instanceName) {
        String command = String.format("virsh start %s || true", instanceName);
        sshService.executeCommand(node, command);
    }

    public void migrate(Node currentNode, Node targetNode, String instanceName) {
        String command = String.format("""
                            scp /var/lib/libvirt/images/%s-seed.iso root@%s:/var/lib/libvirt/images/%s-seed.iso
                            virsh migrate \\
                              --live \\
                              --persistent \\
                              --undefinesource \\
                              --verbose \\
                              %s \\
                              qemu+ssh://%s/system
                        """,
                instanceName, targetNode.getIp(), instanceName,
                instanceName, targetNode.getIp());
        log.info("command migrate: {}", command);
        sshService.executeCommand(currentNode, command, 999999999);
    }

    public void updateConfig(Node node, String instanceName, Integer vcpu, Integer ram, Integer disk) {
        long ramMb = ram * 1024L;
        String command = String.format("""
                virsh destroy %s > /dev/null 2>&1
                virsh setmaxmem %s %dM --config
                virsh setmem %s %dM --config
                virsh setvcpus %s %d --maximum --config
                virsh setvcpus %s %d --config
                rbd resize --pool %s --image %s --size %dG
                
                rbd resize --pool %s --image %s --size %dG
                
                virsh start %s > /dev/null 2>&1
                """,
                instanceName,
                instanceName, ramMb,
                instanceName, ramMb ,
                instanceName, vcpu,
                instanceName, vcpu,
                Constant.CEPH_VM_POOL, instanceName, disk,
                Constant.CEPH_VM_POOL, instanceName, disk,
                instanceName);
        
        sshService.executeCommand(node, command);
    }

    public void changePassword(Node node, String networkRouter, String vmIp, String oldPassword, String newPassword) {
        String base64NewPassword = java.util.Base64.getEncoder().encodeToString(newPassword.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        String innerScript = String.format("""
                #!/bin/bash
                echo "root:$(echo '%s' | base64 -d)" | chpasswd
                """, base64NewPassword);
        String base64Script = java.util.Base64.getEncoder().encodeToString(innerScript.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        String safeOldPassword = oldPassword != null ? oldPassword.replace("'", "'\\''") : "";
        String command = String.format("ip netns exec %s sshpass -p '%s' ssh -o StrictHostKeyChecking=no root@%s \"echo '%s' | base64 -d | bash\"", 
                networkRouter, safeOldPassword, vmIp, base64Script);
        sshService.executeCommand(node, command);
    }
}