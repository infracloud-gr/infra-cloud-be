package site.viosmash.infra.dto.request;

import lombok.Data;

@Data
public class ServerCreateRequest {

    private String name;

    private String ip;

    private String username;

    private String password;

    private String sshPrivateKey;

    private Float ram;

    private Integer cpu;

    private Float rootDisk;

    private Integer sshPort;

    private String macAddress;

    private String domain;

    private Integer type;
}