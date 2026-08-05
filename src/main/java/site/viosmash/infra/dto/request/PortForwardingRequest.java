package site.viosmash.infra.dto.request;

import lombok.Data;

@Data
public class PortForwardingRequest {

    private String vmId;

    private int vmPort;

    private int serverPort;

    private Integer status = 1;

    private Boolean isHttp;

    private String prefixDomain;
}