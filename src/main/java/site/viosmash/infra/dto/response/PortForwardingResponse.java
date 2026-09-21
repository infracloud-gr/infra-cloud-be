package site.viosmash.infra.dto.response;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class PortForwardingResponse {

    private String id;

    private String name;

    private int vmPort;

    private int serverPort;

    private Boolean isHttp;

    private String domain;

    private LocalDateTime createdAt;
}
