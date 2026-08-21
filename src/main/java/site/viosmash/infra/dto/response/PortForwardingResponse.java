package site.viosmash.infra.dto.response;

import lombok.Data;

@Data
public class PortForwardingResponse {

    private String id;

    private int vmPort;

    private int serverPort;

    private Boolean isHttp;

    private String domain;
}
