package site.viosmash.infra.dto.request;

import lombok.Data;

@Data
public class PortForwardingRequest {

    private String vmId;

    private int vmPort;

    private int serverPort;

    private Boolean isHttp;

    private String prefixDomain;
}