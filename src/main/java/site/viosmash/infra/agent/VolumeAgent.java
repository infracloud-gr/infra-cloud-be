package site.viosmash.infra.agent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationContext;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import site.viosmash.infra.mq.event.VolumeEvent;
import site.viosmash.infra.service.SshService;
import site.viosmash.infra.util.enums.Constant;
import site.viosmash.infra.util.enums.OperatingSystemType;
import site.viosmash.infra.util.enums.VolumeStatus;

import java.io.IOException;
import java.io.InputStream;


@Service
@RequiredArgsConstructor
@Slf4j
public class VolumeAgent {

    private final SshService sshService;

    private final ApplicationContext context;

    public void create(Node node, String image, int size) {
        String command = String.format("""
             rbd create %s --size %dG   
        """, image, size);

        sshService.executeCommand(node, command);
    }

    public String resize(Node node, String image, int size) {
        String command = String.format("""
             rbd resize %s --size %dG   
        """, image, size);
        return sshService.executeCommand(node, command);
    }

    public void delete(Node node, String image) {
        InputStream localScriptStream = VirtualMachineAgent.class
                .getClassLoader()
                .getResourceAsStream(Constant.DELETE_VOLUME_SCRIPT);

        try {
            String message = sshService.executeScript(node, localScriptStream, image, "delete-volume.sh");
            log.info("VolumeAgent[delete](agent run message: {})({})", message, image);
        } catch (Exception e) {
            e.printStackTrace();
            log.warn("VolumeAgent[delete](agent run message: {})", image);
        }
    }

    public void attach(Node node, String vmId, String image, VolumeEvent listener) {
        InputStream localScriptStream = VirtualMachineAgent.class
                .getClassLoader()
                .getResourceAsStream(Constant.ATTACH_DISK_SCRIPT);
        String parameters = String.format("%s %s", vmId, image);

        try {
            sshService.executeScript(node, localScriptStream, parameters, "attach-disk.sh");
            listener.setStatus(VolumeStatus.IN_USE.getValue());
        } catch (IOException e) {
            listener.setStatus(VolumeStatus.FAILED_ATTACH_OR_DETACH.getValue());
        } finally {
            listener.setAction(1);
            context.publishEvent(listener);
        }
    }

    public void detach(Node node, String vmId, String image, VolumeEvent listener) {
        InputStream localScriptStream = VirtualMachineAgent.class
                .getClassLoader()
                .getResourceAsStream(Constant.DETACH_DISK_SCRIPT);
        String parameters = String.format("%s %s", vmId, image);

        try {
            sshService.executeScript(node, localScriptStream, parameters, "attach-disk.sh");
            listener.setStatus(VolumeStatus.AVAILABLE.getValue());
        } catch (IOException e) {
            listener.setStatus(VolumeStatus.FAILED_ATTACH_OR_DETACH.getValue());
        } finally {
            listener.setAction(2);
            context.publishEvent(listener);
        }
    }
}