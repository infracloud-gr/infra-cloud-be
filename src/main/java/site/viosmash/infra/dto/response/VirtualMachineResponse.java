package site.viosmash.infra.dto.response;

import lombok.Data;
import lombok.NoArgsConstructor;
import site.viosmash.controller.computeServer.vo.ComputeServerRespVO;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
public class VirtualMachineResponse {

    private String id;

    private String name;

    private Integer ram;

    private Integer vCpu;

    private Integer rootDisk;

    private String volumeId;

    private String subnetId;

    private String ip;

    private String firewallId;

    private String sshPrivateKey;

    private Integer status;

    private String password;

    private LocalDateTime createdAt;

    private ComputeServerRespVO computeServer;

    public VirtualMachineResponse(String id, String name, Integer ram, Integer vCpu, Integer rootDisk, String volumeId, String subnetId, String ip, Integer status, String password, LocalDateTime createdAt, ComputeServerRespVO computeServer) {
        this.id = id;
        this.name = name;
        this.ram = ram;
        this.vCpu = vCpu;
        this.rootDisk = rootDisk;
        this.ip = ip;
        this.status = status;
        this.password = password;
        this.volumeId = volumeId;
        this.subnetId = subnetId;
        this.createdAt = createdAt;
        this.computeServer = computeServer;
    }

    public VirtualMachineResponse(String id, String subnetId, String ip, String sshPrivateKey, String password, ComputeServerRespVO computeServer) {
        this.id = id;
        this.subnetId = subnetId;
        this.ip = ip;
        this.sshPrivateKey = sshPrivateKey;
        this.password = password;
        this.computeServer = computeServer;
    }

    public VirtualMachineResponse(String id, String name, String ip, Integer status, LocalDateTime createdAt) {
        this.id = id;
        this.name = name;
        this.ip = ip;
        this.status = status;
        this.createdAt = createdAt;
    }
}