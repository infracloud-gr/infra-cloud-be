package site.viosmash.infra.mq.event;


import lombok.*;
import lombok.experimental.FieldDefaults;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ActivityLogEvent {

    int module;

    int action;

    String ipAddress;

    String userAgent;

    String description;

    String errorMessage;

    String deviceType;

    String osName;

    String browserName;

    int status;

    String createdUser;

    String payloadBefore;

    String payloadAfter;
}
