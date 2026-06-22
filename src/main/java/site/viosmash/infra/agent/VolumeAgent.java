package site.viosmash.infra.agent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationContext;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import site.viosmash.infra.mq.event.VolumeEvent;
import site.viosmash.infra.service.SshService;
import site.viosmash.infra.util.enums.VolumeStatus;


@Service
@RequiredArgsConstructor
@Slf4j
public class VolumeAgent {

    private final SshService sshService;

    private final ApplicationContext context;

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

    public void attach(Node node, String command, VolumeEvent listener) {
        String message = sshService.executeCommand(node, command);
        listener.setStatus(VolumeStatus.IN_USE.getValue());
        listener.setAction(1);
        context.publishEvent(listener);
    }

    public void detach(Node node, String command, VolumeEvent listener) {
        String message = sshService.executeCommand(node, command);
        listener.setStatus(VolumeStatus.AVAILABLE.getValue());
        listener.setAction(2);
        context.publishEvent(listener);
    }
}