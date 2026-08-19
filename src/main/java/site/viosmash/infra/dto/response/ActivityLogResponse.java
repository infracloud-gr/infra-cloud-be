package site.viosmash.infra.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class ActivityLogResponse {

    String id;

    int module;

    int action;

    String ipAddress;

    String userAgent;

    String description;

    String errorMessage;

    private String deviceType;

    private String osName;

    private String browserName;

    private String createdUsername;

    private LocalDateTime createdAt;

    int status;

    String payloadBefore;

    String payloadAfter;
}
