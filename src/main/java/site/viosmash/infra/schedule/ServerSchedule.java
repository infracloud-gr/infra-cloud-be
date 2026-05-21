package site.viosmash.infra.schedule;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import site.viosmash.infra.agent.Node;
import site.viosmash.infra.agent.VolumeAgent;
import site.viosmash.infra.dto.response.PortResponse;
import site.viosmash.infra.dto.response.VirtualMachineResponse;
import site.viosmash.infra.entity.CloudImage;
import site.viosmash.infra.entity.Server;
import site.viosmash.infra.repository.*;
import site.viosmash.infra.service.SshService;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.Constant;
import site.viosmash.infra.util.enums.DeviceType;
import site.viosmash.infra.util.enums.ServerType;
import site.viosmash.infra.util.enums.Status;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class ServerSchedule {

    private final ServerRepository serverRepository;

    private final SshService sshService;

    private final VirtualMachineRepository virtualMachineRepository;

    private final PortRepository portApi;

    private final VolumeRepository volumeRepository;

    private final VolumeAgent volumeAgent;

    private final CloudImageRepository cloudImageRepository;

    private final Util util;

    @Scheduled(fixedRateString = "${schedule.server.fixed-rate}")
    public void checkMountFileSystem() {
        try {
            List<Server> computeServers = serverRepository.findAllByKeyword(ServerType.COMPUTE.getValue(), null, Status.ACTIVE.getValue());
            List<Server> storageServers = serverRepository.findAllByKeyword(ServerType.STORAGE.getValue(), null, Status.ACTIVE.getValue());

            for (Server server : computeServers) {
                for (Server storage : storageServers) {
                    String mountPath = String.format(Constant.SERVER_STORAGE_PATH_ROOT_MOUNT, storage.getId());
                    String remoteMountPath = String.format(
                            "%s:%s",
                            storage.getIp(),
                            Constant.SERVER_STORAGE_PATH_ROOT
                    );
                    Node computeNode = util.copy(server, Node.class);
                    sshService.executeCommand(
                            computeNode,
                            String.format("""
                                        mkdir -p %s
                                        mount -t nfs %s %s
                                    """, mountPath, remoteMountPath, mountPath)
                    );
                }
            }
        } catch (Exception ex) {
            log.error("Command invalid or server disabled: {}", ex);
        }
    }

    @Scheduled(fixedRateString = "${schedule.server.fixed-rate}")
    public void checkVlanPort() {
        List<VirtualMachineResponse> vms = virtualMachineRepository.findAllByKeyword(
                Status.ACTIVE.getValue(),
                Status.ACTIVE.getValue()
        );
        for (VirtualMachineResponse vm : vms) {
            if (vm.getComputeServer().getStatus() == Status.INACTIVE.getValue()) return;
            List<PortResponse> ports = portApi.findAllByKeyword(vm.getId(), DeviceType.VM_INSTANCE.getValue(), null);
            for (PortResponse port : ports) {
                sshService.executeCommand(
                        util.copy(vm.getComputeServer(), Node.class),
                        String.format("""
                                OVS_PORT_NAME=$(sudo virsh domiflist %s | awk -v mac=%s '$5==mac {print $1}')
                                sudo ovs-vsctl set port "$OVS_PORT_NAME" tag=%d
                                """, vm.getId(), port.getMacAddress(), port.getVlanId())
                );
            }
        }
    }

    @Scheduled(fixedRateString = "${schedule.server.fixed-rate}")
    public void updateVncToken() {
        String command = """
                    mkdir -p ~/novnc
                    outfile=~/novnc/console
                    : > "$outfile"
                
                    virsh list --name | sed '/^$/d' | while read -r vm; do
                      display=$(virsh vncdisplay "$vm" | sed -n 's/.*://p')
                      port=$((5900 + display))
                      echo "$vm: 127.0.0.1:$port" >> "$outfile"
                    done
                """;

        try {
            List<Server> computeServers = serverRepository.findAllByKeyword(
                    ServerType.COMPUTE.getValue(),
                    null,
                    Status.ACTIVE.getValue()
            );
            for (Server server : computeServers) {
                Node computeNode = util.copy(server, Node.class);
                sshService.executeCommand(
                        computeNode,
                        String.format(command)
                );
            }
        } catch (Exception ex) {
            log.error("Command invalid or server disabled: {}", ex);
        }
    }

    @Scheduled(fixedRateString = "${schedule.server.fixed-rate}")
    public void autoExportNfs() {
        try {
            List<Server> storageServers = serverRepository.findAllByKeyword(
                    ServerType.STORAGE.getValue(),
                    null,
                    Status.ACTIVE.getValue()
            );
            for (Server storageServer : storageServers) {
                Node node = util.copy(storageServer, Node.class);
                sshService.executeCommand(node, String.format("""
                        mkdir -p %s
                        echo "%s *(rw,sync,no_subtree_check,no_root_squash)" > /etc/exports  
                        exportfs -rav                  
                        """, Constant.SERVER_STORAGE_PATH_ROOT, Constant.SERVER_STORAGE_PATH_ROOT));
            }
        } catch (Exception ex) {
            log.warn("Some server is down or command is not correct: {}", ex);
        }
    }

    @Scheduled(fixedRateString = "${schedule.server.fixed-rate}")
    public void checkServerHealth() {
        List<Server> servers = serverRepository.findAllByKeyword(
                null, null, null
        );
        if (CollectionUtils.isEmpty(servers)) return;

        for (Server server : servers) {
            if (server.getStatus() != Status.DELETED.getValue()) {
                server.setStatus(sshService.isServerAlive(
                        util.copy(server, Node.class), 5000
                ));
            }
        }
        this.serverRepository.saveAll(servers);
    }

    @Scheduled(fixedRateString = "${schedule.server.fixed-rate}")
    public void createStoragePool() {
        List<Server> storageServers = serverRepository.findAllByKeyword(
                ServerType.STORAGE.getValue(), null, Status.ACTIVE.getValue()
        );
        if (CollectionUtils.isEmpty(storageServers)) return;

        for (Server storageServer : storageServers) {
            if (!(storageServer.getIsCreatedPool() != null && storageServer.getIsCreatedPool())) {
                volumeAgent.createPool(util.copy(storageServer, Node.class), storageServer.getExportPath());
                storageServer.setIsCreatedPool(true);
            }
        }
        this.serverRepository.saveAll(storageServers);
    }

//    @Scheduled(fixedRateString = "${schedule.server.fixed-rate}")
//    public void downloadCloudImage() {
//        List<CloudImage> cloudImages = cloudImageRepository.findAll();
//        for (CloudImage cloudImage : cloudImages) {
//            if (cloudImage.getIsDownloaded()) continue;
//
//            Server storageServer = serverRepository
//                    .findById(cloudImage.getStorageServerDownloadId())
//                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy máy chủ lưu chữ: " + cloudImage.getStorageServerDownloadId()));
//            if (storageServer.getStatus() != Status.ACTIVE.getValue()) continue;
//
//            Node node = util.copy(storageServer, Node.class);
//            String command = String.format(
//                    """
//                            sudo mkdir -p %s
//                            sudo wget \"%s\" -O \"%s\"
//                            """,
//                    cloudImage.getDir(),
//                    cloudImage.getDownloadUrl(),
//                    cloudImage.getFullPath()
//            );
//            sshService.executeCommand(node, command);
//            cloudImage.setIsDownloaded(true);
//            log.info("Downloaded cloud image successfully: {}", cloudImage.getName());
//        }
//        this.cloudImageRepository.saveAll(cloudImages);
//    }

    @Scheduled(fixedRateString = "${schedule.server.fixed-rate}")
    public void copySshKey() {
        List<Server> servers = serverRepository.findAllByKeyword(
                null, null, Status.ACTIVE.getValue()
        );
        if (CollectionUtils.isEmpty(servers)) return;

//        for (Server server : servers) {
//            if (server.getStatus() != Status.DELETED.getValue()) {
//                server.setStatus(sshService.isServerAlive(
//                        util.copy(server, Node.class), 5000
//                ));
//            }
//        }
//        this.serverRepository.saveAll(servers);
    }
}