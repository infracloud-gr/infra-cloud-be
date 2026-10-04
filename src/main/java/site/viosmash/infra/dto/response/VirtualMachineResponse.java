package site.viosmash.infra.dto.response;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;
import lombok.NoArgsConstructor;
import site.viosmash.infra.util.enums.Constant;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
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

    private Integer status;

    private String password;

    private LocalDateTime createdAt;

    private ServerResponse computeServer;

    private Integer os;

    private String code;

    private String osName;

    private Number billingType;

    public VirtualMachineResponse(String id, String code, String name, Integer ram, Integer vCpu, Integer rootDisk, String volumeId, String subnetId, String ip, Integer status, String password, LocalDateTime createdAt, ServerResponse computeServer) {
        this.id = id;
        this.code = code;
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

    public VirtualMachineResponse(String id, String code, Integer os, String name, Integer ram, Integer vCpu, Integer rootDisk, String volumeId, String subnetId, String ip, Integer status, String password, LocalDateTime createdAt, ServerResponse computeServer) {
        this.id = id;
        this.code = code;
        this.os = os;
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

    public VirtualMachineResponse(String id, String name, Integer ram, Integer vCpu, Integer rootDisk, String ip, Integer status, String password, LocalDateTime createdAt, String osName) {
        this.id = id;
        this.name = name;
        this.ram = ram;
        this.vCpu = vCpu;
        this.rootDisk = rootDisk;
        this.ip = ip;
        this.status = status;
        this.password = password;
        this.createdAt = createdAt;
        this.osName = osName;
    }

    public VirtualMachineResponse(String id, String code, String subnetId, String ip, String password, ServerResponse computeServer, Number x) {
        this.id = id;
        this.code = code;
        this.subnetId = subnetId;
        this.ip = ip;
        this.password = password;
        this.computeServer = computeServer;
    }

    public VirtualMachineResponse(String id, String code, String name, String ip, Integer status, LocalDateTime createdAt, Number billingType) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.ip = ip;
        this.status = status;
        this.createdAt = createdAt;
        this.billingType = billingType;
    }

    @JsonIgnore
    public String getImage() {
        return Constant.CEPH_VM_POOL + "/" + getId();
    }
}