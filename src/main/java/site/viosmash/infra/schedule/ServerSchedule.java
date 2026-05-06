package site.viosmash.infra.schedule;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import site.viosmash.cli.Node;
import site.viosmash.cli.SshService;
import site.viosmash.controller.virutalMachine.vo.VirtualMachineRespVO;
import site.viosmash.dal.dataobject.ComputeServer;
import site.viosmash.dal.dataobject.VirtualMachine;
import site.viosmash.dal.repository.ComputeServerRepository;
import site.viosmash.dal.repository.VirtualMachineRepository;
import site.viosmash.network.api.port.PortApi;
import site.viosmash.network.api.port.vo.PortDTO;
import site.viosmash.storage.api.storageServer.StorageServerApi;
import site.viosmash.storage.api.storageServer.StorageServerDTO;
import site.viosmash.storage.enums.StoragePath;
import viosmash.common.constants.Status;
import viosmash.common.object.ObjectUtils;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class ServerSchedule {

    private final ComputeServerRepository computeServerRepository;

    private final StorageServerApi storageServerApi;

    private final SshService sshService;

    private final VirtualMachineRepository virtualMachineRepository;

    private final PortApi portApi;

    private final StorageServerRepository storageServerRepository;

    private final VolumeAgent volumeAgent;

    private final CloudImageRepository cloudImageRepository;

    @Scheduled(fixedRate = 30000)
    public void checkMountFileSystem() {
        try {
            List<ComputeServer> computeServers = computeServerRepository.findAllByStatus(Status.ACTIVE.getValue());
            List<StorageServerDTO> storageServers = storageServerApi.getAll();
            log.info("====================>check mount<=====================");
            for(ComputeServer server : computeServers) {
                for(StorageServerDTO storage : storageServers) {
                    String mountPath = String.format(StoragePath.ROOT_MOUNT, storage.getId());
                    String remoteMountPath = String.format(
                            "%s:%s",
                            storage.getIp(),
                            StoragePath.ROOT
                    );
                    Node computeNode = ObjectUtils.copy(server, Node.class);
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

    @Scheduled(fixedRate = 30_000)
    public void checkVlanPort() {
        List<VirtualMachineRespVO> vms = virtualMachineRepository.getList();
        for(VirtualMachineRespVO vm : vms) {
            if(vm.getComputeServer().getStatus() == Status.INACTIVE.getValue()) return;
            List<PortDTO> ports = portApi.getListByVmId(vm.getId());
            for(PortDTO port : ports) {
                sshService.executeCommand(
                        ObjectUtils.copy(vm.getComputeServer(), Node.class),
                        String.format("""
                    OVS_PORT_NAME=$(sudo virsh domiflist %s | awk -v mac=%s '$5==mac {print $1}')
                    sudo ovs-vsctl set port "$OVS_PORT_NAME" tag=%d
                    """, vm.getId(), port.getMacAddress(), port.getVlanId())
                );
            }
        }
    }

//    @Scheduled(fixedRate = 30_000)
//    public void checkServerProperties() {
//        List<ComputeServer> computeServers = computeServerRepository.findAllByStatus(Status.ACTIVE.getValue());
//
//        for (ComputeServer server : computeServers) {
//            String command =
//                    "free -m | awk '/Mem:/ {print $3}' && df -m / | awk 'NR==2 {print $3}'";
//
//            String result = sshService.executeCommand(
//                    ObjectUtils.copy(server, Node.class),
//                    command
//            );
//
//            String[] lines = result.trim().split("\\R");
//
//            float usedRam = Float.parseFloat(lines[0]);
//            float usedRootDisk = Float.parseFloat(lines[1]);
//
//            server.setUsedRam(usedRam);
//            server.setUsedDisk(usedRootDisk);
//        }
//
//        computeServerRepository.saveAll(computeServers);
//    }

    @Scheduled(fixedRate = 30_000)
    public void checkServerHealth() {
        List<ComputeServer> computeServers = computeServerRepository.findAll();

        for (ComputeServer server : computeServers) {
            server.setStatus(sshService.isServerAlive(
                    ObjectUtils.copy(server, Node.class),
                    5000
            ));
        }

        computeServerRepository.saveAll(computeServers);
    }

    @Scheduled(fixedRate = 30_000)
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
            List<ComputeServer> computeServers = computeServerRepository.findAllByStatus(Status.ACTIVE.getValue());
            for(ComputeServer server : computeServers) {
                Node computeNode = ObjectUtils.copy(server, Node.class);
                sshService.executeCommand(
                        computeNode,
                        String.format(command)
                );
            }
        } catch (Exception ex) {
            log.error("Command invalid or server disabled: {}", ex);
        }
    }

    @Scheduled(fixedRate = 30_000)
    public void autoExportNfs() {
        try {
            log.info("================ Check export NFS ==================");
            List<StorageServer> storageServers = storageServerRepository.findAllByStatus(Status.ACTIVE.getValue());
            for(StorageServer storageServer : storageServers) {
                Node node = ObjectUtils.copy(storageServer, Node.class);
                sshService.executeCommand(node, String.format("""
                    mkdir -p %s
                    echo "%s *(rw,sync,no_subtree_check,no_root_squash)" > /etc/exports  
                    exportfs -rav                  
                    """, StoragePath.ROOT, StoragePath.ROOT));
            }
        } catch (Exception ex) {
            log.warn("Some server is down or command is not correct: {}", ex);
        }
    }

    @Scheduled(fixedRate = 30_000)
    public void checkServerStatus() {
        List<StorageServer> storageServers = storageServerRepository.findAll();
        if(CollectionUtils.isEmpty(storageServers)) return;
        for(StorageServer storageServer : storageServers) {
            if(storageServer.getStatus() != Status.DELETED.getValue()) {
                storageServer.setStatus(sshService.isServerAlive(
                        ObjectUtils.copy(storageServer, Node.class),
                        5000
                ));
            }
        }
        this.storageServerRepository.saveAll(storageServers);
    }

    @Scheduled(fixedRate = 30_000)
    public void createStoragePool() {
        List<StorageServer> storageServers = storageServerRepository.findAllByStatus(Status.ACTIVE.getValue());
        if(CollectionUtils.isEmpty(storageServers)) return;
        for(StorageServer storageServer : storageServers) {
            if(!(storageServer.getIsCreatedPool() != null && storageServer.getIsCreatedPool())) {
                volumeAgent.createPool(ObjectUtils.copy(storageServer, Node.class), storageServer.getExportPath());
                storageServer.setIsCreatedPool(true);
            }
        }
        this.storageServerRepository.saveAll(storageServers);
    }

    @Scheduled(fixedRate = 30_000)
    public void downloadCloudImage() {
        List<CloudImage> cloudImages = cloudImageRepository.findAll();
        for (CloudImage cloudImage : cloudImages) {
            if(cloudImage.getIsDownloaded()) continue;
            StorageServer storageServer = storageServerRepository.findById(cloudImage.getStorageServerDownloadId())
                    .orElseThrow(() -> exception(404, "Không tìm thấy máy chủ lưu chữ: " + cloudImage.getStorageServerDownloadId()));
            if(storageServer.getStatus() != Status.ACTIVE.getValue()) continue;

            log.info("Downloading cloud image: {}", cloudImage.getName());
            Node node = ObjectUtils.copy(storageServer, Node.class);
            String command = String.format(
                    """
                    sudo mkdir -p %s
                    sudo wget \"%s\" -O \"%s\"
                    """,
                    cloudImage.getDir(),
                    cloudImage.getDownloadUrl(),
                    cloudImage.getFullPath()
            );
            sshService.executeCommand(node, command);
            cloudImage.setIsDownloaded(true);
            log.info("Downloaded cloud image successfully: {}", cloudImage.getName());
        }
        this.cloudImageRepository.saveAll(cloudImages);
    }
}