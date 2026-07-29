package site.viosmash.infra.dto.request;

import lombok.Data;

@Data
public class ServerUpdateRequest {

    private String name;

    private String ip;

    private String privateIp;

    private String username;

    private String password;

    private Float ram;

    private Integer cpu;

    private Float rootDisk;

    private Integer sshPort;

    private Integer status;

    private String macAddress;

    private String domain;

    private Integer type;

    private String sshKeyId;

    private String publicDomain;

    private String privateDomain;
}