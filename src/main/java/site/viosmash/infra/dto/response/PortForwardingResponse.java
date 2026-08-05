package site.viosmash.infra.dto.response;

import lombok.Data;

@Data
public class PortForwardingResponse {

    private int vmPort;

    private int serverPort;

    private Boolean isHttp;

    private String domain;
}
