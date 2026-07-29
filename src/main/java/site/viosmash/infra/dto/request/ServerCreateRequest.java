package site.viosmash.infra.dto.request;

import lombok.Data;

@Data
public class ServerCreateRequest {

    private String name;

    private String ip;

    private String privateIp;

    private String username;

    private String password;

    private String sshKeyId;

    private Float ram;

    private Integer cpu;

    private Float rootDisk;

    private Integer sshPort;

    private String macAddress;

    private String privateDomain;

    private String publicDomain;

    private Integer type;
}