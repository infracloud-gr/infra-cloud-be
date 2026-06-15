package site.viosmash.infra.agent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import site.viosmash.infra.service.SshService;

@Service
@RequiredArgsConstructor
@Slf4j
public class SnapshotAgent {

    private final SshService sshService;

    @Async
    public void revert(Node node, String vmId, String name) {
        String command = String.format("""
                     virsh snapshot-revert %s %s
                """, vmId, name);
        String message = sshService.executeCommand(node, command);
        log.info("SnapshotAgent[delete](agent run message: {})", message);
    }

    @Async
    public void delete(Node node, String vmId, String name) {
        String command = String.format("""
                    virsh snapshot-delete %s %s    
                """, vmId, name);
        String message = sshService.executeCommand(node, command);
        log.info("SnapshotAgent[delete](agent run message: {})", message);
    }

    @Async
    public void create(Node node, String vmId, String name, String description) {
        String command = String.format("""
                     virsh snapshot-create-as %s %s   --description "%s"
                """, vmId, name, description);
        String result = sshService.executeCommand(node, command);
        log.info("[success][SnapshotAgent][create][message][{}]", result.isEmpty() ? "Success" : result);
    }
}