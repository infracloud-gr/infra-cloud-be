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
    public void create(Node node, String image, String prefix) {
        String snapshot = image + "@" + prefix;
        String command = String.format("""
            rbd snap create %s
        """, snapshot);
        String message = sshService.executeCommand(node, command);
        log.debug("SnapshotAgent[create](agent run message: {})", message);
    }

    @Async
    public void delete(Node node, String image, String prefix) {
        String snapshot = image + "@" + prefix;
        String command = String.format("""
            rbd snap rm %s
        """, snapshot);
        String message = sshService.executeCommand(node, command);
        log.debug("SnapshotAgent[delete](agent run message: {})", message);
    }

    @Async
    public void revert(Node node, String image, String prefix) {
        String command = String.format("""
             rbd ->   
        """);
        String result = sshService.executeCommand(node, command);
        log.debug("[success][SnapshotAgent][revert][message][{}]", result);
    }
}