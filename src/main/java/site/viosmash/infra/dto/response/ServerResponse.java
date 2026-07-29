package site.viosmash.infra.dto.response;

import jakarta.persistence.Column;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class ServerResponse {

    private String id;

    private String ip;

    private String privateIp;

    private String name;

    private String username;

    private String password;

    private String sshPrivateKey;

    private Float ram;

    private Integer cpu;

    private Float rootDisk;

    private Float usedRam;

    private Integer usedCpu;

    private Float usedDisk;

    private Integer status;

    private Integer sshPort;

    private String macAddress;

    private String privateDomain;

    private String publicDomain;

    private Integer type;

    public ServerResponse(String id, String ip, String privateIp, String name,
                          Integer status, String macAddress,
                          Integer sshPort, String privateDomain, String publicDomain, Integer type) {
        this.id = id;
        this.ip = ip;
        this.privateIp = privateIp;
        this.name = name;
        this.status = status;
        this.macAddress = macAddress;
        this.sshPort = sshPort;
        this.privateDomain = privateDomain;
        this.publicDomain = publicDomain;
        this.type = type;
    }

    public ServerResponse(String id, String ip, String privateIp, String name,
                          String username, String password, Float ram,
                          Integer cpu, Float rootDisk, Float usedRam, Integer usedCpu, Float usedDisk,
                          Integer status, Integer sshPort,
                          String macAddress, String privateDomain, String publicDomain) {
        this.id = id;
        this.ip = ip;
        this.privateIp = privateIp;
        this.name = name;
        this.username = username;
        this.password = password;
        this.ram = ram;
        this.cpu = cpu;
        this.rootDisk = rootDisk;
        this.usedRam = usedRam;
        this.usedCpu = usedCpu;
        this.usedDisk = usedDisk;
        this.status = status;
        this.sshPort = sshPort;
        this.macAddress = macAddress;
        this.privateDomain = privateDomain;
        this.publicDomain = publicDomain;
    }
}