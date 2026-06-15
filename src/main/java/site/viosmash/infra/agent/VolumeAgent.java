package site.viosmash.infra.agent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import site.viosmash.infra.service.SshService;


@Service
@RequiredArgsConstructor
@Slf4j
public class VolumeAgent {

    private final SshService sshService;

    public String size(Node node, String fileNamePath, int resizeGB) {
        String command = String.format("qemu-img resize %s +%dG", fileNamePath, resizeGB);
        return sshService.executeCommand(node, command);
    }

    @Async
    public String delete(Node node, String fileNamePath) {
        String command = "rm " + fileNamePath;
        String message = sshService.executeCommand(node, command);

        log.info("VolumeAgent[delete](agent run message: {})", message);
        return message;
    }

    public String checkExportNfsHeath(Node node) {
        String command = """
                sudo exportfs -a && \
                sudo systemctl restart nfs-server
                """;

        String message = sshService.executeCommand(node, command);
        log.info("VolumeAgent[checkExportNfsHeath](agent run message: {})", message);
        return message;
    }

    public String create(Node storageNode, String fileNamePath, int sizeGB) {
        String command = String.format("qemu-img create -f qcow2 %s %dG", fileNamePath, sizeGB);

        return sshService.executeCommand(storageNode, command);
    }
}