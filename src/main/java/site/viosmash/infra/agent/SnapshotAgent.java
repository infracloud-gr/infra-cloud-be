package site.viosmash.infra.agent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import site.viosmash.infra.service.SshService;

@Service
@RequiredArgsConstructor
@Slf4j
public class SnapshotAgent {

    private final SshService sshService;

    public void create(Node node, String image, String prefix) {
        String snapshot = image + "@" + prefix;
        String command = String.format("""
                    rbd snap create %s
                """, snapshot);
        sshService.executeCommand(node, command);
    }

    public void delete(Node node, String image, String prefix) {
        String snapshot = image + "@" + prefix;
        String command = String.format("""
                    rbd snap rm %s
                """, snapshot);
        sshService.executeCommand(node, command);
    }

    public void revert(Node node, String image, String prefix) {
        String snapshot = image + "@" + prefix;
        String vmId = image.split("/")[1];
        String command = String.format("""
                     virsh destroy %s
                     rbd snap rollback %s
                     virsh start %s
                """, vmId, snapshot, vmId);
        sshService.executeCommand(node, command);
    }
}